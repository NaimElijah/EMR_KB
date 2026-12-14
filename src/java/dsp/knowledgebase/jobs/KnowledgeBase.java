package dsp.knowledgebase.jobs;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.util.ToolRunner;

/**
 * Entry point of the jar. Runs one job per call, so that each job is its own EMR step and a failed
 * one can be repeated without reading the corpus again.
 */
public final class KnowledgeBase {

    private static final Map<String, KnowledgeBaseJob> JOBS =
            new TreeMap<>(
                    Map.of(
                            "count-pairs", new PairsCountJob(),
                            "count-stripes", new StripesCountJob(),
                            "join", new JoinJob(),
                            "sort", new SortJob()));

    static final String USAGE =
            "Usage: hadoop jar knowledge-base.jar "
                    + KnowledgeBase.class.getName()
                    + " <job> [-D setting=value ...] <input folder> <output folder>,"
                    + " where <job> is one of "
                    + JOBS.keySet();

    private KnowledgeBase() {}

    /** Runs the job that the first argument names, and exits with 1 if it failed. */
    public static void main(String[] arguments) throws Exception {
        System.exit(run(new Configuration(), arguments));
    }

    /**
     * @param arguments the job name, optional Hadoop settings, the input folder and the output
     *     folder
     * @return 0 if the job succeeded, 1 if it failed
     * @throws IllegalArgumentException if the arguments do not name a job and two folders
     */
    static int run(Configuration configuration, String[] arguments) throws Exception {
        if (arguments.length == 0) {
            throw new IllegalArgumentException("No job named. " + USAGE);
        }
        String[] jobArguments = Arrays.copyOfRange(arguments, 1, arguments.length);
        return ToolRunner.run(configuration, jobNamed(arguments[0]), jobArguments);
    }

    /**
     * @throws IllegalArgumentException if there is no such job
     */
    static KnowledgeBaseJob jobNamed(String name) {
        KnowledgeBaseJob job = JOBS.get(name);
        if (job == null) {
            throw new IllegalArgumentException("No job '" + name + "'. " + USAGE);
        }
        return job;
    }
}
