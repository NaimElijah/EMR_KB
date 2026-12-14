package dsp.knowledgebase.records;

import dsp.knowledgebase.core.CorpusPart;
import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;
import org.apache.hadoop.io.Writable;
import org.apache.hadoop.io.WritableUtils;

/** How often a trigram occurs in each part of the corpus. Small counts take one byte each. */
public final class PartCounts implements Writable {

    private long inEvenYears;
    private long inOddYears;

    /** Zero in both parts. Hadoop also needs this constructor. */
    public PartCounts() {}

    /** The given occurrences in each part. */
    public PartCounts(long inEvenYears, long inOddYears) {
        this.inEvenYears = inEvenYears;
        this.inOddYears = inOddYears;
    }

    /** Occurrences in part 0. */
    public long inEvenYears() {
        return inEvenYears;
    }

    /** Occurrences in part 1. */
    public long inOddYears() {
        return inOddYears;
    }

    /** Occurrences in the whole corpus: r in the formula. */
    public long total() {
        return inEvenYears + inOddYears;
    }

    /** Adds occurrences to one part. */
    public void add(CorpusPart part, long occurrences) {
        switch (part) {
            case EVEN_YEARS -> inEvenYears += occurrences;
            case ODD_YEARS -> inOddYears += occurrences;
        }
    }

    /** Adds the counts of {@code other}, part by part. */
    public void addAll(PartCounts other) {
        inEvenYears += other.inEvenYears;
        inOddYears += other.inOddYears;
    }

    @Override
    public void write(DataOutput out) throws IOException {
        WritableUtils.writeVLong(out, inEvenYears);
        WritableUtils.writeVLong(out, inOddYears);
    }

    @Override
    public void readFields(DataInput in) throws IOException {
        inEvenYears = WritableUtils.readVLong(in);
        inOddYears = WritableUtils.readVLong(in);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PartCounts counts
                && inEvenYears == counts.inEvenYears
                && inOddYears == counts.inOddYears;
    }

    @Override
    public int hashCode() {
        return Objects.hash(inEvenYears, inOddYears);
    }

    @Override
    public String toString() {
        return inEvenYears + "\t" + inOddYears;
    }
}
