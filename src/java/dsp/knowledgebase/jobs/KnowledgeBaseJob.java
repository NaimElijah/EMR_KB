package dsp.knowledgebase.jobs;

import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.conf.Configured;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.lib.input.FileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.FileOutputFormat;
import org.apache.hadoop.util.Tool;

/** One MapReduce job of the pipeline. It reads one folder and writes another. */
public abstract class KnowledgeBaseJob extends Configured implements Tool {

    /**
     * Setting that turns local aggregation in the mappers on or off. It changes how many records
     * are sent, never the result. On by default.
     */
    public static final String LOCAL_AGGREGATION = "knowledgebase.local.aggregation";

    /**
     * Runs the job and waits for it to end.
     *
     * @param arguments the input folder and the output folder, which must not exist yet
     * @return 0 if the job succeeded, 1 if it failed
     * @throws IllegalArgumentException if there are not exactly two arguments
     */
    @Override
    public final int run(String[] arguments)
            throws IOException, InterruptedException, ClassNotFoundException {
        if (arguments.length != 2) {
            throw new IllegalArgumentException(
                    "Expected an input and an output folder. " + KnowledgeBase.USAGE);
        }
        return run(new Path(arguments[0]), new Path(arguments[1])).isSuccessful() ? 0 : 1;
    }

    /** Runs the job, waits for it to end, and returns it with its counters. */
    abstract Job run(Path input, Path output)
            throws IOException, InterruptedException, ClassNotFoundException;

    /** A job that reads {@code input} and writes {@code output}; the caller sets the rest. */
    final Job createJob(String name, Path input, Path output) throws IOException {
        Job job = Job.getInstance(getConf(), name);
        job.setJarByClass(KnowledgeBaseJob.class);
        FileInputFormat.addInputPath(job, input);
        FileOutputFormat.setOutputPath(job, output);
        return job;
    }

    /**
     * Whether {@link #LOCAL_AGGREGATION} is on.
     *
     * <p>Hadoop's own {@code getBoolean} would read a typing error as "on", and the statistics of a
     * long run would end up under the wrong heading.
     *
     * @throws IllegalArgumentException if the setting is neither {@code true} nor {@code false}
     */
    static boolean usesLocalAggregation(Configuration configuration) {
        String setting = configuration.getTrimmed(LOCAL_AGGREGATION, "true");
        return switch (setting) {
            case "true" -> true;
            case "false" -> false;
            default ->
                    throw new IllegalArgumentException(
                            LOCAL_AGGREGATION + " must be true or false, got '" + setting + "'");
        };
    }
}
