package dsp.knowledgebase.jobs;

import java.io.IOException;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.Path;

/**
 * Keeps N, the occurrences of all kept trigrams, next to the output of the count job.
 *
 * <p>N is known only when all count reducers have finished, and the join job runs as a separate
 * step. Storing it means a failed join can be repeated without reading the whole corpus again.
 */
final class CorpusTotal {

    /** Hadoop ignores input files whose name starts with an underscore. */
    private static final String FILE_NAME = "_corpus-total";

    private CorpusTotal() {}

    static void save(long total, Path countsFolder, Configuration configuration)
            throws IOException {
        Path file = new Path(countsFolder, FILE_NAME);
        try (FSDataOutputStream out = file.getFileSystem(configuration).create(file)) {
            out.writeLong(total);
        }
    }

    /**
     * @throws java.io.FileNotFoundException if {@code countsFolder} is not the output of a finished
     *     count job
     */
    static long load(Path countsFolder, Configuration configuration) throws IOException {
        Path file = new Path(countsFolder, FILE_NAME);
        try (FSDataInputStream in = file.getFileSystem(configuration).open(file)) {
            return in.readLong();
        }
    }
}
