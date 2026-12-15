package dsp.knowledgebase.jobs;

import dsp.knowledgebase.core.DeletedEstimation;
import dsp.knowledgebase.records.CountSums;
import dsp.knowledgebase.records.JoinKey;
import dsp.knowledgebase.records.JoinValue;
import dsp.knowledgebase.records.PartCounts;
import dsp.knowledgebase.records.RankedTrigram;
import java.io.IOException;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.io.WritableComparable;
import org.apache.hadoop.io.WritableComparator;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Partitioner;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.SequenceFileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.SequenceFileOutputFormat;

/**
 * Computes the probability of every trigram.
 *
 * <p>A trigram that occurs r times needs the sums N_r^0 + N_r^1 and T_r^01 + T_r^10. This is a join
 * on r in the reducer: the sums and the trigrams go to the same reduce call, and the key sorts the
 * sums first. The reducer then knows the probability before the first trigram arrives, and holds
 * only two numbers. No list of the trigrams of one r is ever held in memory.
 *
 * <p>Input: the output of a count job. Output: {@link RankedTrigram}, not sorted yet.
 */
public final class JoinJob extends KnowledgeBaseJob {

    private static final String TOTAL_OCCURRENCES = "knowledgebase.total.occurrences";

    @Override
    Job run(Path input, Path output)
            throws IOException, InterruptedException, ClassNotFoundException {
        boolean localAggregation = usesLocalAggregation(getConf());
        Job job = createJob("join counts and compute probabilities", input, output);
        job.getConfiguration().setLong(TOTAL_OCCURRENCES, CorpusTotal.load(input, getConf()));
        job.setInputFormatClass(SequenceFileInputFormat.class);
        job.setMapperClass(SumsAndTrigramMapper.class);
        job.setMapOutputKeyClass(JoinKey.class);
        job.setMapOutputValueClass(JoinValue.class);
        if (localAggregation) {
            job.setCombinerClass(SumsCombiner.class);
        }
        job.setPartitionerClass(OccurrencesPartitioner.class);
        job.setGroupingComparatorClass(SameOccurrencesComparator.class);
        job.setReducerClass(ProbabilityReducer.class);
        job.setOutputKeyClass(RankedTrigram.class);
        job.setOutputValueClass(NullWritable.class);
        job.setOutputFormatClass(SequenceFileOutputFormat.class);
        job.waitForCompletion(true);
        return job;
    }

    /** Sends each trigram to its r, and its share of the sums to the r of each part. */
    static final class SumsAndTrigramMapper extends Mapper<Text, PartCounts, JoinKey, JoinValue> {

        @Override
        protected void map(Text trigram, PartCounts counts, Context context)
                throws IOException, InterruptedException {
            sendSums(counts.inEvenYears(), counts.inOddYears(), context);
            sendSums(counts.inOddYears(), counts.inEvenYears(), context);
            context.write(JoinKey.forTrigrams(counts.total()), JoinValue.of(trigram.toString()));
        }

        private static void sendSums(long inThisPart, long inOtherPart, Context context)
                throws IOException, InterruptedException {
            // Every trigram occurs at least once, so nobody looks up the sums for zero.
            if (inThisPart > 0) {
                context.write(
                        JoinKey.forSums(inThisPart), JoinValue.of(new CountSums(1, inOtherPart)));
            }
        }
    }

    /**
     * Adds up the sums of one r on the mapper's side, and passes trigrams on as they are.
     *
     * <p>Hadoop groups a combiner's input by the whole key, so one call sees only sums or only
     * trigrams.
     */
    static final class SumsCombiner extends Reducer<JoinKey, JoinValue, JoinKey, JoinValue> {

        @Override
        protected void reduce(JoinKey key, Iterable<JoinValue> values, Context context)
                throws IOException, InterruptedException {
            CountSums sums = new CountSums();
            for (JoinValue value : values) {
                if (value.isTrigram()) {
                    context.write(key, value);
                } else {
                    sums.add(value.sums());
                }
            }
            if (sums.trigrams() > 0) {
                context.write(key, JoinValue.of(sums));
            }
        }
    }

    /** Sends the sums and the trigrams of one r to the same reducer. */
    static final class OccurrencesPartitioner extends Partitioner<JoinKey, JoinValue> {

        @Override
        public int getPartition(JoinKey key, JoinValue value, int reducers) {
            return (Long.hashCode(key.occurrences()) & Integer.MAX_VALUE) % reducers;
        }
    }

    /** Puts the sums and the trigrams of one r in the same reduce call. */
    static final class SameOccurrencesComparator extends WritableComparator {

        SameOccurrencesComparator() {
            super(JoinKey.class, true);
        }

        @Override
        @SuppressWarnings("rawtypes") // The overridden method is declared with raw types.
        public int compare(WritableComparable first, WritableComparable second) {
            return Long.compare(((JoinKey) first).occurrences(), ((JoinKey) second).occurrences());
        }
    }

    /** Receives the sums of one r, then the trigrams that occur r times. */
    static final class ProbabilityReducer
            extends Reducer<JoinKey, JoinValue, RankedTrigram, NullWritable> {

        private long totalOccurrences;

        @Override
        protected void setup(Context context) {
            totalOccurrences = context.getConfiguration().getLong(TOTAL_OCCURRENCES, 0);
        }

        @Override
        protected void reduce(JoinKey key, Iterable<JoinValue> values, Context context)
                throws IOException, InterruptedException {
            CountSums sums = new CountSums();
            boolean hasTrigrams = false;
            for (JoinValue value : values) {
                hasTrigrams |= value.isTrigram();
                if (!value.isTrigram()) {
                    sums.add(value.sums());
                } else if (sums.trigrams() == 0) {
                    // 0/0: no trigram occurs exactly r times in either part.
                    context.getCounter(KnowledgeBaseCounter.TRIGRAMS_WITHOUT_PROBABILITY)
                            .increment(1);
                    context.getCounter(KnowledgeBaseCounter.OCCURRENCES_WITHOUT_PROBABILITY)
                            .increment(key.occurrences());
                } else {
                    double probability =
                            DeletedEstimation.probability(
                                    sums.trigrams(),
                                    sums.occurrencesInOtherPart(),
                                    totalOccurrences);
                    context.write(
                            RankedTrigram.of(value.trigram(), probability), NullWritable.get());
                }
            }
            context.getCounter(KnowledgeBaseCounter.DISTINCT_JOIN_KEYS)
                    .increment((sums.trigrams() > 0 ? 1 : 0) + (hasTrigrams ? 1 : 0));
        }
    }
}
