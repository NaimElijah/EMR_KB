package dsp.knowledgebase.jobs;

import dsp.knowledgebase.records.RankedTrigram;
import java.io.IOException;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.NullWritable;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.Mapper;
import org.apache.hadoop.mapreduce.Reducer;
import org.apache.hadoop.mapreduce.lib.input.SequenceFileInputFormat;
import org.apache.hadoop.mapreduce.lib.output.TextOutputFormat;
import org.apache.hadoop.mapreduce.lib.partition.InputSampler;
import org.apache.hadoop.mapreduce.lib.partition.TotalOrderPartitioner;

/**
 * Sorts the knowledge base by word pair, then by falling probability.
 *
 * <p>The shuffle does all the work: the order is {@link RankedTrigram}'s own, and the mapper and
 * the reducer only pass records on. Each reducer gets one alphabetical range, so the output files,
 * read in order, form one sorted list.
 *
 * <p>Input: the output of the join job. Output: text lines of trigram, tab, probability.
 */
public final class SortJob extends KnowledgeBaseJob {

    /** Share of the records that the sampler looks at: all of them, so small inputs work too. */
    private static final double SAMPLED_SHARE = 1.0;

    /** Keys the sampler holds in memory to choose the ranges from. */
    private static final int MAX_SAMPLES = 10_000;

    /**
     * Input splits the sampler reads, or more if they hold fewer than {@link #MAX_SAMPLES}. Each
     * split has trigrams from the whole alphabet, so two are enough, and reading them is the only
     * work that the cluster has to wait for.
     */
    private static final int SAMPLED_SPLITS = 2;

    @Override
    Job run(Path input, Path output)
            throws IOException, InterruptedException, ClassNotFoundException {
        Job job = createJob("sort by word pair and probability", input, output);
        job.setInputFormatClass(SequenceFileInputFormat.class);
        job.setMapperClass(Mapper.class);
        job.setReducerClass(Reducer.class);
        job.setOutputKeyClass(RankedTrigram.class);
        job.setOutputValueClass(NullWritable.class);
        job.setOutputFormatClass(TextOutputFormat.class);
        if (job.getNumReduceTasks() > 1) {
            splitAlphabetBetweenReducers(job, output);
        }
        job.waitForCompletion(true);
        return job;
    }

    /**
     * Samples the input and gives each reducer a range with about the same number of trigrams. With
     * fewer trigrams than reducers there is nothing to split, so one reducer sorts them all.
     */
    private static void splitAlphabetBetweenReducers(Job job, Path output)
            throws IOException, InterruptedException, ClassNotFoundException {
        // Hadoop creates the sample as an Object[], so a more precise type would fail at run time.
        InputSampler.Sampler<Object, NullWritable> sampler =
                new InputSampler.RandomSampler<>(SAMPLED_SHARE, MAX_SAMPLES, SAMPLED_SPLITS);
        Object[] sample = sampler.getSample(new SequenceFileInputFormat<>(), job);
        if (sample.length < job.getNumReduceTasks()) {
            job.setNumReduceTasks(1);
            return;
        }
        Path rangesFile = new Path(output.getParent(), "_" + output.getName() + "-ranges");
        TotalOrderPartitioner.setPartitionFile(job.getConfiguration(), rangesFile);
        job.setPartitionerClass(TotalOrderPartitioner.class);
        InputSampler.Sampler<Object, NullWritable> sampleAlreadyTaken = (format, sameJob) -> sample;
        InputSampler.writePartitionFile(job, sampleAlreadyTaken);
        rangesFile.getFileSystem(job.getConfiguration()).deleteOnExit(rangesFile);
    }
}
