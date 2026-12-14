package dsp.knowledgebase.records;

import dsp.knowledgebase.core.CorpusPart;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.io.Writable;
import org.apache.hadoop.io.WritableUtils;

/**
 * A stripe: the words that follow one word pair, with the counts of each trigram they form.
 *
 * <p>Held in memory as a whole. Its size is the number of different next words of one pair, which
 * the assignment allows the stripes reducer to hold (the {@code Hsum} table).
 */
public final class NextWordCounts implements Writable {

    private final Map<String, PartCounts> countsByNextWord = new HashMap<>();

    /** Adds occurrences of the trigram that {@code nextWord} completes. */
    public void add(String nextWord, CorpusPart part, long occurrences) {
        countsOf(nextWord).add(part, occurrences);
    }

    /** Adds another stripe of the same word pair. {@code other} may be reused afterwards. */
    public void addAll(NextWordCounts other) {
        other.countsByNextWord.forEach((nextWord, counts) -> countsOf(nextWord).addAll(counts));
    }

    /**
     * The counts by next word, in no particular order. The counts are the stripe's own objects, not
     * copies, because a stripe can be large. Callers must not change them.
     */
    public Map<String, PartCounts> asMap() {
        return Collections.unmodifiableMap(countsByNextWord);
    }

    @Override
    public void write(DataOutput out) throws IOException {
        WritableUtils.writeVInt(out, countsByNextWord.size());
        for (Map.Entry<String, PartCounts> entry : countsByNextWord.entrySet()) {
            Text.writeString(out, entry.getKey());
            entry.getValue().write(out);
        }
    }

    @Override
    public void readFields(DataInput in) throws IOException {
        countsByNextWord.clear();
        int size = WritableUtils.readVInt(in);
        for (int i = 0; i < size; i++) {
            String nextWord = Text.readString(in);
            countsOf(nextWord).readFields(in);
        }
    }

    private PartCounts countsOf(String nextWord) {
        return countsByNextWord.computeIfAbsent(nextWord, word -> new PartCounts());
    }
}
