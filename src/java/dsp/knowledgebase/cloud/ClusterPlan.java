package dsp.knowledgebase.cloud;

import dsp.knowledgebase.jobs.KnowledgeBase;
import dsp.knowledgebase.jobs.KnowledgeBaseJob;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;
import software.amazon.awssdk.services.emr.model.ActionOnFailure;
import software.amazon.awssdk.services.emr.model.Application;
import software.amazon.awssdk.services.emr.model.HadoopJarStepConfig;
import software.amazon.awssdk.services.emr.model.JobFlowInstancesConfig;
import software.amazon.awssdk.services.emr.model.PlacementType;
import software.amazon.awssdk.services.emr.model.RunJobFlowRequest;
import software.amazon.awssdk.services.emr.model.StepConfig;
import software.amazon.awssdk.services.emr.model.Tag;

/**
 * One cluster and the work it does: three steps (count, join, sort) for each version.
 *
 * @param bucket our S3 bucket, for the jar, the results and the logs
 * @param runName the folder in the bucket that holds everything of this run
 * @param corpus the input of the count jobs, as {@code s3://bucket/key}
 * @param workers machines that run tasks, besides the primary node that coordinates them
 * @param versions what to run, in this order
 */
record ClusterPlan(
        String bucket, String runName, String corpus, int workers, List<Version> versions) {

    static final String USAGE =
            "Usage: <bucket> <run name> <corpus> <workers> <version>..., where <version> is one of "
                    + Version.labels();

    private static final String EMR_RELEASE = "emr-7.14.0";
    private static final String INSTANCE_TYPE = "m4.large";
    private static final String AVAILABILITY_ZONE = "us-east-1a";

    /** The Learner Lab allows 9 running instances, and one of them is the primary node. */
    private static final int MAX_WORKERS = 8;

    /**
     * As many as fit into an m4.large: EMR gives tasks 6 GB of its memory, and a reducer takes 3.
     * The application master also takes 3, so the last reducer starts when another one ends.
     */
    private static final int REDUCERS_PER_WORKER = 2;

    /**
     * Starts the reducers of the count job when all mappers have finished, and not after 5% of
     * them, which is Hadoop's default. A waiting reducer holds the memory of two mappers.
     */
    private static final String REDUCERS_AFTER_MAPPERS =
            "mapreduce.job.reduce.slowstart.completedmaps=1.0";

    /**
     * A mapper reads at least 256 MB of the corpus. With Hadoop's usual smaller splits, starting
     * the thousands of mappers would take a noticeable part of the run.
     */
    private static final long MIN_SPLIT_BYTES = 256L * 1024 * 1024;

    private static final Pattern RUN_NAME = Pattern.compile("[A-Za-z0-9-]+");
    private static final Pattern S3_PATH = Pattern.compile("s3://([^/]+)/(.+)");

    ClusterPlan {
        if (!RUN_NAME.matcher(runName).matches()) {
            throw new IllegalArgumentException(
                    "The run name must be letters, digits and hyphens, got '" + runName + "'");
        }
        if (!S3_PATH.matcher(corpus).matches()) {
            throw new IllegalArgumentException(
                    "The corpus must be s3://bucket/key, got '" + corpus + "'");
        }
        if (workers < 1 || workers > MAX_WORKERS) {
            throw new IllegalArgumentException(
                    "Workers must be 1 to " + MAX_WORKERS + ", got " + workers);
        }
        if (versions.isEmpty() || new HashSet<>(versions).size() < versions.size()) {
            throw new IllegalArgumentException("Name each version once. " + USAGE);
        }
    }

    /**
     * @throws IllegalArgumentException if the arguments do not follow {@link #USAGE}
     */
    static ClusterPlan fromArguments(String[] arguments) {
        if (arguments.length < 5) {
            throw new IllegalArgumentException("Too few arguments. " + USAGE);
        }
        List<Version> versions = Arrays.stream(arguments).skip(4).map(Version::ofLabel).toList();
        return new ClusterPlan(
                arguments[0], arguments[1], arguments[2], parseWorkers(arguments[3]), versions);
    }

    private static int parseWorkers(String workers) {
        try {
            return Integer.parseInt(workers);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Workers must be a number, got '" + workers + "'", e);
        }
    }

    String corpusBucket() {
        return S3_PATH.matcher(corpus).replaceFirst("$1");
    }

    String corpusKey() {
        return S3_PATH.matcher(corpus).replaceFirst("$2");
    }

    /** Where the jar is stored inside {@link #bucket}. */
    String jarKey() {
        return runName + "/knowledge-base.jar";
    }

    /**
     * The request that starts the cluster. The cluster shuts itself down after the last step, or as
     * soon as a step fails.
     */
    RunJobFlowRequest toRequest() {
        return RunJobFlowRequest.builder()
                .name("knowledge base, " + runName)
                .releaseLabel(EMR_RELEASE)
                .applications(Application.builder().name("Hadoop").build())
                .serviceRole("EMR_DefaultRole")
                .jobFlowRole("EMR_EC2_DefaultRole")
                .logUri(runFolder() + "/logs/")
                .instances(
                        JobFlowInstancesConfig.builder()
                                .instanceCount(1 + workers)
                                .masterInstanceType(INSTANCE_TYPE)
                                .slaveInstanceType(INSTANCE_TYPE)
                                .placement(
                                        PlacementType.builder()
                                                .availabilityZone(AVAILABILITY_ZONE)
                                                .build())
                                .keepJobFlowAliveWhenNoSteps(false)
                                .terminationProtected(false)
                                .build())
                .steps(versions.stream().flatMap(version -> steps(version).stream()).toList())
                .tags(Tag.builder().key("project").value("emr-kb").build())
                .build();
    }

    private List<StepConfig> steps(Version version) {
        String folder = runFolder() + "/" + version.label;
        String reducers = "mapreduce.job.reduces=" + REDUCERS_PER_WORKER * workers;
        String aggregation = KnowledgeBaseJob.LOCAL_AGGREGATION + "=" + version.localAggregation;
        String splitSize = "mapreduce.input.fileinputformat.split.minsize=" + MIN_SPLIT_BYTES;
        return List.of(
                step(
                        version.label + ": count",
                        version.countJob,
                        List.of(reducers, aggregation, splitSize, REDUCERS_AFTER_MAPPERS),
                        corpus,
                        folder + "/counts"),
                step(
                        version.label + ": join",
                        "join",
                        List.of(reducers, aggregation),
                        folder + "/counts",
                        folder + "/joined"),
                step(
                        version.label + ": sort",
                        "sort",
                        List.of(reducers),
                        folder + "/joined",
                        folder + "/output"));
    }

    private StepConfig step(
            String name, String job, List<String> settings, String input, String output) {
        List<String> arguments = new ArrayList<>();
        arguments.add(job);
        for (String setting : settings) {
            arguments.add("-D");
            arguments.add(setting);
        }
        arguments.add(input);
        arguments.add(output);
        return StepConfig.builder()
                .name(name)
                .actionOnFailure(ActionOnFailure.TERMINATE_CLUSTER)
                .hadoopJarStep(
                        HadoopJarStepConfig.builder()
                                .jar("s3://" + bucket + "/" + jarKey())
                                .mainClass(KnowledgeBase.class.getName())
                                .args(arguments)
                                .build())
                .build();
    }

    private String runFolder() {
        return "s3://" + bucket + "/" + runName;
    }
}
