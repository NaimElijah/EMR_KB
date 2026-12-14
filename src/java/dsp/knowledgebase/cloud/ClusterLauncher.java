package dsp.knowledgebase.cloud;

import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.emr.EmrClient;
import software.amazon.awssdk.services.emr.model.RunJobFlowRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Uploads the jar and starts an EMR cluster that runs our jobs. Runs on our own computer, returns
 * as soon as the cluster is starting, and leaves the cluster to shut itself down.
 */
public final class ClusterLauncher {

    private static final Logger LOG = LoggerFactory.getLogger(ClusterLauncher.class);

    /** The corpus is stored here. Reading it from another region would be slower and cost extra. */
    private static final Region REGION = Region.US_EAST_1;

    private static final Path JAR = Path.of("target", "knowledge-base.jar");

    private ClusterLauncher() {}

    /**
     * @param arguments see {@link ClusterPlan#USAGE}
     */
    public static void main(String[] arguments) {
        ClusterPlan plan = ClusterPlan.fromArguments(arguments);
        try (S3Client s3 = S3Client.builder().region(REGION).build();
                EmrClient emr = createEmrClient()) {
            LOG.info(
                    "Started cluster {} with {} workers. It shuts itself down.",
                    launch(plan, s3, emr),
                    plan.workers());
        }
    }

    /**
     * Never repeats a request. If the answer to "start a cluster" got lost, the library would send
     * it again and start a second paid cluster without telling us. After an error, look for a
     * running cluster in the EMR console before launching again.
     */
    private static EmrClient createEmrClient() {
        return EmrClient.builder()
                .region(REGION)
                .overrideConfiguration(
                        options -> options.retryStrategy(AwsRetryStrategy.doNotRetry()))
                .build();
    }

    /**
     * Checks everything that can be checked for free, uploads the jar and starts the cluster.
     *
     * @return the id of the cluster
     * @throws IllegalArgumentException if the bucket is not ours, the run name is taken or the
     *     corpus does not exist. Nothing has been uploaded or started then.
     */
    static String launch(ClusterPlan plan, S3Client s3, EmrClient emr) {
        requireOwnBucket(plan, s3);
        requireUnusedRunName(plan, s3);
        requireCorpus(plan, s3);
        s3.putObject(
                PutObjectRequest.builder().bucket(plan.bucket()).key(plan.jarKey()).build(), JAR);
        RunJobFlowRequest request = plan.toRequest();
        return emr.runJobFlow(request).jobFlowId();
    }

    /**
     * A deleted bucket's name can be registered by anyone, and the cluster runs the jar it finds
     * there, so the bucket must be in our own account.
     */
    private static void requireOwnBucket(ClusterPlan plan, S3Client s3) {
        boolean ours =
                s3.listBuckets().buckets().stream()
                        .anyMatch(bucket -> bucket.name().equals(plan.bucket()));
        if (!ours) {
            throw new IllegalArgumentException(
                    "This AWS account has no bucket named '" + plan.bucket() + "'");
        }
    }

    /** Hadoop refuses to overwrite results, but only after we have paid for starting a cluster. */
    private static void requireUnusedRunName(ClusterPlan plan, S3Client s3) {
        if (exists(plan.bucket(), plan.runName() + "/", s3)) {
            throw new IllegalArgumentException(
                    "The bucket already has a run named '" + plan.runName() + "'. Pick another.");
        }
    }

    private static void requireCorpus(ClusterPlan plan, S3Client s3) {
        if (!exists(plan.corpusBucket(), plan.corpusKey(), s3)) {
            throw new IllegalArgumentException("Nothing is stored at " + plan.corpus());
        }
    }

    private static boolean exists(String bucket, String prefix, S3Client s3) {
        ListObjectsV2Request request =
                ListObjectsV2Request.builder().bucket(bucket).prefix(prefix).maxKeys(1).build();
        return s3.listObjectsV2(request).keyCount() > 0;
    }
}
