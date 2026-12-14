package dsp.knowledgebase.jobs;

import dsp.knowledgebase.core.CorpusRow;
import dsp.knowledgebase.core.CorpusRowParser;
import dsp.knowledgebase.core.MalformedRowException;
import dsp.knowledgebase.core.StopWords;
import dsp.knowledgebase.core.Trigram;
import dsp.knowledgebase.core.TrigramFilter;
import java.io.IOException;
import java.util.Optional;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.io.Writable;
import org.apache.hadoop.mapreduce.Mapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads corpus rows, drops the unwanted ones, and adds up the rest before sending them.
 *
 * <p>The rows of one n-gram follow each other in the corpus, one per year. The mapper adds rows up
 * while the key stays the same and sends the sum when it changes, so it remembers a single key and
 * its value. Different trigrams of one word pair are mostly far apart, so stripes sends only a
 * little less than pairs. If the rows were in another order the mapper would send more records, and
 * the reducers would still compute the same counts. With local aggregation off, it sends one record
 * per row.
 *
 * @param <V> the counts that belong to one key
 */
abstract class CountMapper<V extends Writable> extends Mapper<LongWritable, Text, Text, V> {

    private static final Logger LOG = LoggerFactory.getLogger(CountMapper.class);

    private final CorpusRowParser parser = new CorpusRowParser(new TrigramFilter(StopWords.load()));
    private final Text key = new Text();
    private boolean localAggregation;
    private boolean malformedRowLogged;
    private Trigram currentTrigram;
    private V currentCounts;

    /** The key under which {@code trigram} is counted. */
    abstract String keyOf(Trigram trigram);

    /** Whether {@link #keyOf} is the same for both. Called for every kept row, so keep it cheap. */
    abstract boolean haveSameKey(Trigram first, Trigram second);

    abstract V noCounts();

    abstract void add(CorpusRow row, V counts);

    @Override
    protected final void setup(Context context) {
        localAggregation = KnowledgeBaseJob.usesLocalAggregation(context.getConfiguration());
    }

    @Override
    protected final void map(LongWritable rowNumber, Text row, Context context)
            throws IOException, InterruptedException {
        Optional<CorpusRow> keptRow;
        try {
            keptRow = parser.parse(row.getBytes(), row.getLength());
        } catch (MalformedRowException e) {
            // One bad row must not stop a run over 12 billion. The counter makes it visible.
            context.getCounter(KnowledgeBaseCounter.MALFORMED_ROWS).increment(1);
            if (!malformedRowLogged) {
                LOG.warn("First malformed row of this task: row {}", rowNumber, e);
                malformedRowLogged = true;
            }
            return;
        }
        if (keptRow.isPresent()) {
            count(keptRow.get(), context);
        }
    }

    private void count(CorpusRow row, Context context) throws IOException, InterruptedException {
        boolean continuesCurrentKey =
                localAggregation
                        && currentTrigram != null
                        && haveSameKey(row.trigram(), currentTrigram);
        if (!continuesCurrentKey) {
            sendCurrent(context);
            currentTrigram = row.trigram();
            currentCounts = noCounts();
        }
        add(row, currentCounts);
    }

    @Override
    protected final void cleanup(Context context) throws IOException, InterruptedException {
        sendCurrent(context);
    }

    private void sendCurrent(Context context) throws IOException, InterruptedException {
        if (currentTrigram != null) {
            key.set(keyOf(currentTrigram));
            context.write(key, currentCounts);
        }
    }
}
