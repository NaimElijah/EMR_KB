package dsp.knowledgebase.jobs;

import dsp.knowledgebase.core.CorpusRow;
import dsp.knowledgebase.core.Trigram;
import dsp.knowledgebase.records.PartCounts;
import java.io.IOException;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Reducer;

/**
 * The count job in pairs style: one record per trigram, with the whole trigram as the key.
 *
 * <p>Mappers and reducers hold the counts of a single trigram, so this makes no assumption about
 * memory.
 */
public final class PairsCountJob extends CountJob {

    /** Creates the job. Hadoop passes its settings in before it runs. */
    public PairsCountJob() {
        super("count, pairs");
    }

    @Override
    void setMapperAndReducer(Job job) {
        job.setMapperClass(PairsMapper.class);
        job.setMapOutputValueClass(PartCounts.class);
        job.setReducerClass(PairsReducer.class);
    }

    static final class PairsMapper extends CountMapper<PartCounts> {

        @Override
        String keyOf(Trigram trigram) {
            return trigram.toString();
        }

        @Override
        boolean haveSameKey(Trigram first, Trigram second) {
            return first.equals(second);
        }

        @Override
        PartCounts noCounts() {
            return new PartCounts();
        }

        @Override
        void add(CorpusRow row, PartCounts counts) {
            counts.add(row.part(), row.occurrences());
        }
    }

    /** Adds up the counts of one trigram. */
    static final class PairsReducer extends Reducer<Text, PartCounts, Text, PartCounts> {

        @Override
        protected void reduce(Text trigram, Iterable<PartCounts> partialCounts, Context context)
                throws IOException, InterruptedException {
            PartCounts sum = new PartCounts();
            for (PartCounts counts : partialCounts) {
                sum.addAll(counts);
            }
            CountJob.writeCounts(trigram, sum, context);
        }
    }
}
