package dsp.knowledgebase.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;

/**
 * Parses 162,005 rows of the real corpus and compares the counts with ones that a separate Python
 * program computed from the same rows.
 */
class RealCorpusSampleTest {

    @Test
    void GivenRealCorpusRows_WhenParsedAndSummed_ThenCountsMatchTheIndependentOnes()
            throws IOException, MalformedRowException {
        CorpusRowParser parser = new CorpusRowParser(new TrigramFilter(StopWords.load()));
        Map<String, long[]> countsByTrigram = new TreeMap<>();

        try (InputStream rows = new GZIPInputStream(open("/corpus-sample.tsv.gz"));
                BufferedReader reader = utf8Reader(rows)) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                byte[] row = line.getBytes(StandardCharsets.UTF_8);
                parser.parse(row, row.length)
                        .ifPresent(
                                kept ->
                                        countsByTrigram
                                                        .computeIfAbsent(
                                                                kept.trigram().toString(),
                                                                unused -> new long[2])[
                                                        kept.part().ordinal()] +=
                                                kept.occurrences());
            }
        }

        String actual =
                countsByTrigram.entrySet().stream()
                        .map(e -> e.getKey() + "\t" + e.getValue()[0] + "\t" + e.getValue()[1])
                        .collect(Collectors.joining("\n"));
        assertEquals(expectedCounts(), actual);
    }

    private static String expectedCounts() throws IOException {
        try (BufferedReader reader = utf8Reader(open("/corpus-sample-expected-counts.tsv"))) {
            return reader.lines().collect(Collectors.joining("\n"));
        }
    }

    private static InputStream open(String resource) {
        return RealCorpusSampleTest.class.getResourceAsStream(resource);
    }

    private static BufferedReader utf8Reader(InputStream stream) {
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }
}
