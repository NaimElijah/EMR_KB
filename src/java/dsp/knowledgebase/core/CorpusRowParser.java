package dsp.knowledgebase.core;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * Reads rows of the Google Books 3-gram corpus: n-gram, year, occurrences, pages and books,
 * separated by tabs.
 *
 * <p>The rows of one n-gram follow each other, one per year. The parser remembers its decision
 * about the last n-gram, so it filters each n-gram once and not once per year. The result does not
 * depend on that order. Not thread-safe.
 */
public final class CorpusRowParser {

    private static final int COLUMNS_AFTER_NGRAM = 4;
    private static final int YEAR = 0;
    private static final int OCCURRENCES = 1;

    private final TrigramFilter filter;

    private byte[] lastNgram = new byte[0];
    private Optional<Trigram> lastDecision = Optional.empty();

    /** A parser that keeps the n-grams that {@code filter} keeps. */
    public CorpusRowParser(TrigramFilter filter) {
        this.filter = filter;
    }

    /**
     * Parses the first {@code length} bytes of {@code row}.
     *
     * @return the row, or empty if its n-gram is dropped by the filter. The other columns of a
     *     dropped row are not checked.
     * @throws MalformedRowException if the row has no tab, or if a kept row lacks a column or has a
     *     year or count that is not a number, or a count below 1
     */
    public Optional<CorpusRow> parse(byte[] row, int length) throws MalformedRowException {
        int ngramLength = indexOfFirstTab(row, length);
        if (!Arrays.equals(row, 0, ngramLength, lastNgram, 0, lastNgram.length)) {
            lastNgram = Arrays.copyOf(row, ngramLength);
            lastDecision = filter.keep(lastNgram, ngramLength);
        }
        if (lastDecision.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(parseCounts(lastDecision.get(), row, length));
    }

    private CorpusRow parseCounts(Trigram trigram, byte[] row, int length)
            throws MalformedRowException {
        int countsStart = lastNgram.length + 1;
        String counts =
                new String(row, countsStart, length - countsStart, StandardCharsets.US_ASCII);
        String[] columns = counts.split("\t", -1);
        if (columns.length != COLUMNS_AFTER_NGRAM) {
            throw new MalformedRowException(
                    "Expected "
                            + COLUMNS_AFTER_NGRAM
                            + " columns after '"
                            + trigram
                            + "', got '"
                            + counts
                            + "'");
        }
        try {
            int year = Integer.parseInt(columns[YEAR]);
            long occurrences = Long.parseLong(columns[OCCURRENCES]);
            if (occurrences < 1) {
                throw new MalformedRowException(
                        "'" + trigram + "' has " + occurrences + " occurrences in " + year);
            }
            return new CorpusRow(trigram, CorpusPart.ofYear(year), occurrences);
        } catch (NumberFormatException e) {
            throw new MalformedRowException(
                    "Year or count of '" + trigram + "' is not a number: '" + counts + "'", e);
        }
    }

    private static int indexOfFirstTab(byte[] row, int length) throws MalformedRowException {
        for (int i = 0; i < length; i++) {
            if (row[i] == '\t') {
                return i;
            }
        }
        throw new MalformedRowException(
                "No tab in row '" + new String(row, 0, length, StandardCharsets.UTF_8) + "'");
    }
}
