package dsp.knowledgebase.core;

/** The deleted-estimation probability of a trigram (Manning and Schütze, section 6.2.4). */
public final class DeletedEstimation {

    private DeletedEstimation() {}

    /**
     * Computes P = (T_r^01 + T_r^10) / (N * (N_r^0 + N_r^1)) for a trigram that occurs r times in
     * the whole corpus.
     *
     * @param trigrams N_r^0 + N_r^1: trigrams that occur exactly r times in one part, summed over
     *     both parts
     * @param occurrencesInOtherPart T_r^01 + T_r^10: how often those trigrams occur in the other
     *     part
     * @param totalOccurrences N: occurrences of all kept trigrams in the whole corpus
     * @throws IllegalArgumentException if {@code trigrams} is below 1, which is the 0/0 case that
     *     callers must leave out, or if another argument is out of range
     */
    public static double probability(
            long trigrams, long occurrencesInOtherPart, long totalOccurrences) {
        if (trigrams < 1 || occurrencesInOtherPart < 0 || totalOccurrences < 1) {
            throw new IllegalArgumentException(
                    "No probability for trigrams="
                            + trigrams
                            + ", occurrencesInOtherPart="
                            + occurrencesInOtherPart
                            + ", totalOccurrences="
                            + totalOccurrences);
        }
        // Dividing twice avoids the product N * (N_r^0 + N_r^1), which can overflow a long.
        return (double) occurrencesInOtherPart / trigrams / totalOccurrences;
    }
}
