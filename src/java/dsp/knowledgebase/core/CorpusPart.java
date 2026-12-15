package dsp.knowledgebase.core;

/**
 * The two parts of the corpus that deleted estimation compares.
 *
 * <p>The corpus is split by publication year, so each book falls entirely in one part. Splitting
 * the file in the middle instead would put all rows of a trigram in the same part, and every
 * trigram would occur 0 times in the other part.
 */
public enum CorpusPart {
    /** Part 0 of the formula. */
    EVEN_YEARS,
    /** Part 1 of the formula. */
    ODD_YEARS;

    /** The part that holds the books published in {@code year}. */
    public static CorpusPart ofYear(int year) {
        return year % 2 == 0 ? EVEN_YEARS : ODD_YEARS;
    }
}
