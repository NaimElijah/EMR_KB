package dsp.knowledgebase.records;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;
import org.apache.hadoop.io.Writable;
import org.apache.hadoop.io.WritableUtils;

/**
 * Sums over the trigrams that occur exactly r times in one part of the corpus.
 *
 * <p>The formula uses the two parts only as N_r^0 + N_r^1 and T_r^01 + T_r^10, so one pair of sums
 * covers both parts.
 */
public final class CountSums implements Writable {

    private long trigrams;
    private long occurrencesInOtherPart;

    /** Both sums zero. Hadoop also needs this constructor. */
    public CountSums() {}

    /** The given sums. A single trigram contributes 1 and its occurrences in the other part. */
    public CountSums(long trigrams, long occurrencesInOtherPart) {
        this.trigrams = trigrams;
        this.occurrencesInOtherPart = occurrencesInOtherPart;
    }

    /** N_r^0 + N_r^1. */
    public long trigrams() {
        return trigrams;
    }

    /** T_r^01 + T_r^10. */
    public long occurrencesInOtherPart() {
        return occurrencesInOtherPart;
    }

    /** Adds both sums of {@code other}. */
    public void add(CountSums other) {
        trigrams += other.trigrams;
        occurrencesInOtherPart += other.occurrencesInOtherPart;
    }

    @Override
    public void write(DataOutput out) throws IOException {
        WritableUtils.writeVLong(out, trigrams);
        WritableUtils.writeVLong(out, occurrencesInOtherPart);
    }

    @Override
    public void readFields(DataInput in) throws IOException {
        trigrams = WritableUtils.readVLong(in);
        occurrencesInOtherPart = WritableUtils.readVLong(in);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CountSums sums
                && trigrams == sums.trigrams
                && occurrencesInOtherPart == sums.occurrencesInOtherPart;
    }

    @Override
    public int hashCode() {
        return Objects.hash(trigrams, occurrencesInOtherPart);
    }

    @Override
    public String toString() {
        return trigrams + "\t" + occurrencesInOtherPart;
    }
}
