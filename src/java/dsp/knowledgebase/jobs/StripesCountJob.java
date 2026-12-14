package dsp.knowledgebase.jobs;

import dsp.knowledgebase.core.CorpusRow;
import dsp.knowledgebase.core.Trigram;
import dsp.knowledgebase.records.NextWordCounts;
import dsp.knowledgebase.records.PartCounts;
import java.io.IOException;
import java.util.Map;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Reducer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The count job in stripes style: the key is the first two words, and the value holds the counts of
 * every third word seen after them.
 *
 * <p>Assumes that the stripe of one word pair fits in a reducer's memory. A stripe has one entry
 * per different next word, so it grows with the vocabulary and not with the length of the corpus. A
 * mapper also holds one stripe, which is never larger than the reducer's stripe for the same pair.
 */
public final class StripesCountJob extends CountJob {

    /** Creates the job. Hadoop passes its settings in before it runs. */
    public StripesCountJob() {
        super("count, stripes");
    }

    @Override
    void setMapperAndReducer(Job job) {
        job.setMapperClass(StripesMapper.class);
        job.setMapOutputValueClass(NextWordCounts.class);
        job.setReducerClass(StripesReducer.class);
    }

    static final class StripesMapper extends CountMapper<NextWordCounts> {

        @Override
        String keyOf(Trigram trigram) {
            return trigram.wordPair();
        }

        @Override
        boolean haveSameKey(Trigram first, Trigram second) {
            return first.firstWord().equals(second.firstWord())
                    && first.secondWord().equals(second.secondWord());
        }

        @Override
        NextWordCounts noCounts() {
            return new NextWordCounts();
        }

        @Override
        void add(CorpusRow row, NextWordCounts stripe) {
            stripe.add(row.trigram().thirdWord(), row.part(), row.occurrences());
        }
    }

    /** Merges the stripes of one word pair, then writes one record per trigram, as pairs does. */
    static final class StripesReducer extends Reducer<Text, NextWordCounts, Text, PartCounts> {

        private static final Logger LOG = LoggerFactory.getLogger(StripesReducer.class);

        private final Text trigram = new Text();
        private String pairOfLargestStripe = "";
        private int largestStripe;

        @Override
        protected void reduce(Text wordPair, Iterable<NextWordCounts> stripes, Context context)
                throws IOException, InterruptedException {
            NextWordCounts sum = new NextWordCounts();
            for (NextWordCounts stripe : stripes) {
                sum.addAll(stripe);
            }
            String pair = wordPair.toString();
            for (Map.Entry<String, PartCounts> next : sum.asMap().entrySet()) {
                trigram.set(pair + " " + next.getKey());
                CountJob.writeCounts(trigram, next.getValue(), context);
            }
            if (sum.asMap().size() > largestStripe) {
                largestStripe = sum.asMap().size();
                pairOfLargestStripe = pair;
            }
        }

        /** Logs the figure that the memory assumption rests on. */
        @Override
        protected void cleanup(Context context) {
            LOG.info(
                    "Largest stripe of this reducer: '{}' with {} next words",
                    pairOfLargestStripe,
                    largestStripe);
        }
    }
}
