package dsp.knowledgebase.records;

import org.apache.hadoop.io.GenericWritable;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.io.Writable;

/**
 * Value of the join job: either {@link CountSums} or a trigram.
 *
 * <p>A Hadoop job has a single map output value class, so this wraps the two. It costs one byte per
 * record.
 */
public final class JoinValue extends GenericWritable {

    // GenericWritable writes a type as its position in this array.
    @SuppressWarnings("unchecked") // Java cannot create a generic array without this warning.
    private static final Class<? extends Writable>[] TYPES =
            (Class<? extends Writable>[]) new Class<?>[] {CountSums.class, Text.class};

    /** For Hadoop, which fills the value with {@link #readFields}. */
    public JoinValue() {}

    /** A value that holds sums. */
    public static JoinValue of(CountSums sums) {
        JoinValue value = new JoinValue();
        value.set(sums);
        return value;
    }

    /** A value that holds a trigram: three words, separated by spaces. */
    public static JoinValue of(String trigram) {
        JoinValue value = new JoinValue();
        value.set(new Text(trigram));
        return value;
    }

    /** Whether this value holds a trigram, and not sums. */
    public boolean isTrigram() {
        return get() instanceof Text;
    }

    /**
     * The sums.
     *
     * @throws ClassCastException if this value holds a trigram
     */
    public CountSums sums() {
        return (CountSums) get();
    }

    /**
     * The three words, separated by spaces.
     *
     * @throws ClassCastException if this value holds sums
     */
    public String trigram() {
        return ((Text) get()).toString();
    }

    @Override
    protected Class<? extends Writable>[] getTypes() {
        return TYPES;
    }
}
