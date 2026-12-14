package dsp.knowledgebase.records;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Objects;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.io.WritableComparable;

/**
 * Key of the sort job: a trigram with its probability, ordered the way the knowledge base is.
 *
 * <p>The order is word pair ascending, then probability descending, then next word ascending. The
 * last one is not required, but trigrams with equal counts always have equal probabilities, and it
 * makes every run produce the same list.
 */
public final class RankedTrigram implements WritableComparable<RankedTrigram> {

    private String wordPair = "";
    private double probability;
    private String nextWord = "";

    /** For Hadoop, which fills the key with {@link #readFields}. */
    public RankedTrigram() {}

    /**
     * @param wordPair the first two words, separated by a space. A space sorts before every letter,
     *     so comparing the joined text gives the same order as comparing word by word.
     */
    public RankedTrigram(String wordPair, double probability, String nextWord) {
        this.wordPair = wordPair;
        this.probability = probability;
        this.nextWord = nextWord;
    }

    /**
     * @param trigram three words, separated by spaces
     */
    public static RankedTrigram of(String trigram, double probability) {
        int lastSpace = trigram.lastIndexOf(' ');
        return new RankedTrigram(
                trigram.substring(0, lastSpace), probability, trigram.substring(lastSpace + 1));
    }

    /** The three words, separated by spaces. */
    public String trigram() {
        return wordPair + " " + nextWord;
    }

    @Override
    public int compareTo(RankedTrigram other) {
        int byPair = wordPair.compareTo(other.wordPair);
        if (byPair != 0) {
            return byPair;
        }
        int byProbabilityDescending = Double.compare(other.probability, probability);
        return byProbabilityDescending != 0
                ? byProbabilityDescending
                : nextWord.compareTo(other.nextWord);
    }

    @Override
    public void write(DataOutput out) throws IOException {
        Text.writeString(out, wordPair);
        out.writeDouble(probability);
        Text.writeString(out, nextWord);
    }

    @Override
    public void readFields(DataInput in) throws IOException {
        wordPair = Text.readString(in);
        probability = in.readDouble();
        nextWord = Text.readString(in);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RankedTrigram trigram && compareTo(trigram) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(wordPair, probability, nextWord);
    }

    /** A line of the knowledge base: trigram, tab, probability. */
    @Override
    public String toString() {
        return trigram() + "\t" + probability;
    }
}
