package dsp.knowledgebase.records;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;
import org.apache.hadoop.io.WritableComparable;
import org.apache.hadoop.io.WritableUtils;

/**
 * Key of the join job: a number of occurrences r, and whether the value holds sums for r or a
 * trigram that occurs r times.
 *
 * <p>For the same r, sums sort before trigrams. The reducer therefore knows the probability before
 * the first trigram arrives and never has to hold the trigrams in memory.
 */
public final class JoinKey implements WritableComparable<JoinKey> {

    private long occurrences;
    private boolean forTrigram;

    /** For Hadoop, which fills the key with {@link #readFields}. */
    public JoinKey() {}

    private JoinKey(long occurrences, boolean forTrigram) {
        this.occurrences = occurrences;
        this.forTrigram = forTrigram;
    }

    /** Key for sums over the trigrams that occur {@code occurrences} times in one part. */
    public static JoinKey forSums(long occurrences) {
        return new JoinKey(occurrences, false);
    }

    /** Key for a trigram that occurs {@code occurrences} times in the whole corpus. */
    public static JoinKey forTrigrams(long occurrences) {
        return new JoinKey(occurrences, true);
    }

    /** The number of occurrences r that this key stands for. */
    public long occurrences() {
        return occurrences;
    }

    @Override
    public int compareTo(JoinKey other) {
        int byOccurrences = Long.compare(occurrences, other.occurrences);
        return byOccurrences != 0 ? byOccurrences : Boolean.compare(forTrigram, other.forTrigram);
    }

    @Override
    public void write(DataOutput out) throws IOException {
        WritableUtils.writeVLong(out, occurrences);
        out.writeBoolean(forTrigram);
    }

    @Override
    public void readFields(DataInput in) throws IOException {
        occurrences = WritableUtils.readVLong(in);
        forTrigram = in.readBoolean();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof JoinKey key && compareTo(key) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(occurrences, forTrigram);
    }

    @Override
    public String toString() {
        return occurrences + (forTrigram ? " trigram" : " sums");
    }
}
