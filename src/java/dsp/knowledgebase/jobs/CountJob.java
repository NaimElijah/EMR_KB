package dsp.knowledgebase.jobs;

import dsp.knowledgebase.records.PartCounts;
import java.io.IOException;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Counters;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.TaskInputOutputContext;
import org.apache.hadoop.mapreduce.lib.input.SequenceFileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.SequenceFileOutputFormat;

/**
 * Counts every kept trigram in both parts of the corpus. Pairs and stripes differ only in what they
 * send from the mappers to the reducers.
 *
 * <p>Input: rows of the Google Books 3-gram corpus. Output: trigram and {@link PartCounts}, plus
 * the corpus total for the join job.
 */
abstract class CountJob extends KnowledgeBaseJob {

    private final String name;

    CountJob(String name) {
        this.name = name;
    }

    /** Sets the mapper, the reducer, and the type of the values sent between them. */
    abstract void setMapperAndReducer(Job job);

    /**
     * @throws IOException if every row that should have been kept was malformed, which means the
     *     input is not in the format of the corpus
     */
    @Override
    final Job run(Path input, Path output)
            throws IOException, InterruptedException, ClassNotFoundException {
        usesLocalAggregation(getConf()); // Rejects a wrong setting before the job starts.
        Job job = createJob(name, input, output);
        job.setInputFormatClass(SequenceFileInputFormat.class);
        job.setMapOutputKeyClass(Text.class);
        setMapperAndReducer(job);
        job.setOutputKeyClass(Text.class);
        job.setOutputValueClass(PartCounts.class);
        job.setOutputFormatClass(SequenceFileOutputFormat.class);
        if (job.waitForCompletion(true)) {
            CorpusTotal.save(totalOccurrences(job.getCounters(), input), output, getConf());
        }
        return job;
    }

    /** Writes the final counts of one trigram and adds them to the corpus total. */
    static void writeCounts(
            Text trigram, PartCounts counts, TaskInputOutputContext<?, ?, Text, PartCounts> context)
            throws IOException, InterruptedException {
        context.getCounter(KnowledgeBaseCounter.EVEN_YEAR_OCCURRENCES)
                .increment(counts.inEvenYears());
        context.getCounter(KnowledgeBaseCounter.ODD_YEAR_OCCURRENCES)
                .increment(counts.inOddYears());
        context.write(trigram, counts);
    }

    private static long totalOccurrences(Counters counters, Path input) throws IOException {
        long total =
                counters.findCounter(KnowledgeBaseCounter.EVEN_YEAR_OCCURRENCES).getValue()
                        + counters.findCounter(KnowledgeBaseCounter.ODD_YEAR_OCCURRENCES)
                                .getValue();
        long malformedRows = counters.findCounter(KnowledgeBaseCounter.MALFORMED_ROWS).getValue();
        if (total == 0 && malformedRows > 0) {
            throw new IOException(
                    "No trigram was counted and %d rows of %s are malformed"
                            .formatted(malformedRows, input));
        }
        return total;
    }
}
