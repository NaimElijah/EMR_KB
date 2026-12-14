package dsp.knowledgebase.jobs;

/** What the jobs count while they run. Hadoop prints the totals at the end of each job. */
public enum KnowledgeBaseCounter {
    /** Rows that were skipped because they do not follow the corpus format. */
    MALFORMED_ROWS,
    /** Occurrences of all kept trigrams in part 0. */
    EVEN_YEAR_OCCURRENCES,
    /** Occurrences of all kept trigrams in part 1. */
    ODD_YEAR_OCCURRENCES,
    /**
     * Distinct keys that reach the reducers of the join job. Hadoop's own "Reduce input groups" is
     * lower there, because one reduce call takes the sums and the trigrams of the same r together.
     */
    DISTINCT_JOIN_KEYS,
    /** Trigrams left out because their probability is 0/0. */
    TRIGRAMS_WITHOUT_PROBABILITY,
    /** Occurrences of the trigrams left out because their probability is 0/0. */
    OCCURRENCES_WITHOUT_PROBABILITY
}
