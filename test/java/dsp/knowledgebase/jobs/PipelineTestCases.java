package dsp.knowledgebase.jobs;

import static dsp.knowledgebase.jobs.LocalHadoop.count;
import static dsp.knowledgebase.jobs.LocalHadoop.recordsSentToReducers;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.TaskCounter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What both implementations must do. Each subclass runs these tests with its own count job, through
 * all three jobs, in Hadoop's local mode.
 */
abstract class PipelineTestCases {

    /** The worked example of docs/design/knowledge-base-design.md, section 5. */
    private static final List<String> WORKED_EXAMPLE =
            List.of(
                    "Black Coffee cup\t2001\t1\t1\t1",
                    "black coffee .\t2000\t7\t7\t7",
                    "black coffee cup\t2000\t1\t1\t1",
                    "black coffee table\t2000\t1\t1\t1",
                    "black coffee table\t2001\t1\t1\t1",
                    "black coffee table\t2002\t1\t1\t1",
                    "green tea cup\t2000\t1\t1\t1",
                    "green tea cup\t2001\t2\t1\t1",
                    "green tea garden\t2000\t3\t1\t1",
                    "green tea garden\t2001\t1\t1\t1",
                    "green tea leaves\t2000\t1\t1\t1",
                    "the black coffee\t2001\t9\t9\t9");

    private static final List<String> WORKED_EXAMPLE_TRIGRAMS =
            List.of("black coffee cup", "black coffee table", "green tea leaves", "green tea cup");
    private static final double[] WORKED_EXAMPLE_PROBABILITIES = {
        2.0 / (13 * 2), 1.0 / 13, 9.0 / (13 * 6), 2.0 / (13 * 2)
    };

    private static final String NO_LOCAL_AGGREGATION = "false";

    /** The worked example has ten kept rows. Without local aggregation, each is one record. */
    private static final int KEPT_ROWS = 10;

    @TempDir private Path folder;
    private LocalHadoop hadoop;

    abstract KnowledgeBaseJob countJob();

    /** Different keys of the count job in the worked example. */
    abstract int distinctKeysInWorkedExample();

    final LocalHadoop hadoop() {
        return hadoop;
    }

    @BeforeEach
    void createInputFolder() throws IOException {
        Files.createDirectory(folder.resolve("corpus"));
        hadoop = new LocalHadoop(folder);
    }

    @Test
    void GivenWorkedExample_WhenAllJobsRun_ThenOutputMatchesTheHandCalculation() throws Exception {
        hadoop.writeCorpusFile("corpus/data", WORKED_EXAMPLE);

        Job count = hadoop.run(countJob(), "corpus", "counts");
        Job join = hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        assertOutput(WORKED_EXAMPLE_TRIGRAMS, WORKED_EXAMPLE_PROBABILITIES);
        assertEquals(8, count(count, KnowledgeBaseCounter.EVEN_YEAR_OCCURRENCES));
        assertEquals(5, count(count, KnowledgeBaseCounter.ODD_YEAR_OCCURRENCES));
        assertEquals(1, count(join, KnowledgeBaseCounter.TRIGRAMS_WITHOUT_PROBABILITY));
        assertEquals(4, count(join, KnowledgeBaseCounter.OCCURRENCES_WITHOUT_PROBABILITY));
    }

    @Test
    void GivenLocalAggregation_WhenCountAndJoinRun_ThenOneRecordPerKeyIsSent() throws Exception {
        hadoop.writeCorpusFile("corpus/data", WORKED_EXAMPLE);

        Job count = hadoop.run(countJob(), "corpus", "counts");
        Job join = hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");

        assertEquals(distinctKeysInWorkedExample(), recordsSentToReducers(count));
        assertEquals(distinctKeysInWorkedExample(), count(count, TaskCounter.REDUCE_INPUT_GROUPS));
        // Five trigrams, plus one record of sums for each of the counts 1, 2 and 3.
        assertEquals(5 + 3, recordsSentToReducers(join));
        // Sums for 1, 2 and 3, and trigrams that occur 1, 2, 3 and 4 times.
        assertEquals(3 + 4, count(join, KnowledgeBaseCounter.DISTINCT_JOIN_KEYS));
    }

    @Test
    void GivenNoLocalAggregation_WhenAllJobsRun_ThenMoreRecordsButTheSameOutput() throws Exception {
        hadoop.writeCorpusFile("corpus/data", WORKED_EXAMPLE);
        hadoop.with(KnowledgeBaseJob.LOCAL_AGGREGATION, NO_LOCAL_AGGREGATION);

        Job count = hadoop.run(countJob(), "corpus", "counts");
        Job join = hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        assertOutput(WORKED_EXAMPLE_TRIGRAMS, WORKED_EXAMPLE_PROBABILITIES);
        assertEquals(KEPT_ROWS, recordsSentToReducers(count));
        assertEquals(distinctKeysInWorkedExample(), count(count, TaskCounter.REDUCE_INPUT_GROUPS));
        // Five trigrams, plus one record for each of their nine counts that is not zero.
        assertEquals(5 + 9, recordsSentToReducers(join));
    }

    @Test
    void GivenRealCorpusRowsAndSeveralMappersAndReducers_WhenAllJobsRun_ThenMatchesTheFormula()
            throws Exception {
        writeRealCorpusRowsInFourFiles();
        hadoop.with("mapreduce.job.reduces", "4");

        hadoop.run(countJob(), "corpus", "counts");
        Job join = hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        List<String> expected = readLines("/corpus-sample-expected-output.tsv");
        assertOutput(
                expected.stream().map(line -> line.split("\t")[0]).toList(),
                expected.stream().mapToDouble(l -> Double.parseDouble(l.split("\t")[1])).toArray());
        assertEquals(
                readLines("/corpus-sample-expected-counts.tsv").size() - expected.size(),
                count(join, KnowledgeBaseCounter.TRIGRAMS_WITHOUT_PROBABILITY));
        for (Path file : hadoop.outputFiles("output")) {
            assertTrue(Files.size(file) > 0, file + " is empty: the key ranges are not balanced");
        }
    }

    @Test
    void GivenTrigramWhoseCountOccursOnlyInOnePart_WhenAllJobsRun_ThenListedWithProbabilityZero()
            throws Exception {
        // N_3 = 1 and T_3 = 0, so this is a real zero and not 0/0.
        hadoop.writeCorpusFile("corpus/data", List.of("black coffee cup\t2000\t3\t1\t1"));

        hadoop.run(countJob(), "corpus", "counts");
        Job join = hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        assertOutput(List.of("black coffee cup"), new double[] {0.0});
        assertEquals(0, count(join, KnowledgeBaseCounter.TRIGRAMS_WITHOUT_PROBABILITY));
    }

    @Test
    void GivenMalformedRow_WhenCountRuns_ThenRowIsCountedAndTheOthersStillUsed() throws Exception {
        List<String> rows = new ArrayList<>(WORKED_EXAMPLE);
        rows.add(3, "black coffee cup\t2000\tmany\t1\t1");
        hadoop.writeCorpusFile("corpus/data", rows);

        Job count = hadoop.run(countJob(), "corpus", "counts");
        hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        assertEquals(1, count(count, KnowledgeBaseCounter.MALFORMED_ROWS));
        assertOutput(WORKED_EXAMPLE_TRIGRAMS, WORKED_EXAMPLE_PROBABILITIES);
    }

    @Test
    void GivenOnlyMalformedRows_WhenCountRuns_ThenFailsInsteadOfCountingNothing() throws Exception {
        hadoop.writeCorpusFile("corpus/data", List.of("black coffee cup\t2000\t1\t1"));

        IOException error =
                assertThrows(IOException.class, () -> hadoop.run(countJob(), "corpus", "counts"));

        assertTrue(error.getMessage().contains("1 of its rows are malformed"), error.getMessage());
        assertFalse(Files.exists(folder.resolve("counts/_corpus-total")));
    }

    @Test
    void GivenFewerTrigramsThanReducers_WhenAllJobsRun_ThenStillSorted() throws Exception {
        hadoop.writeCorpusFile("corpus/data", WORKED_EXAMPLE);
        hadoop.with("mapreduce.job.reduces", "5");

        hadoop.run(countJob(), "corpus", "counts");
        hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        assertOutput(WORKED_EXAMPLE_TRIGRAMS, WORKED_EXAMPLE_PROBABILITIES);
    }

    @Test
    void GivenCorpusOfWordPairs_WhenCountRuns_ThenFailsInsteadOfCountingNothing() throws Exception {
        hadoop.writeCorpusFile("corpus/data", List.of("black coffee\t2001\t9\t9\t9"));

        IOException error =
                assertThrows(IOException.class, () -> hadoop.run(countJob(), "corpus", "counts"));

        assertTrue(error.getMessage().contains("0 of its rows are malformed"), error.getMessage());
        assertFalse(Files.exists(folder.resolve("counts/_corpus-total")));
    }

    @Test
    void GivenOnlyTrigramsWithoutAProbability_WhenAllJobsRun_ThenEmptyOutput() throws Exception {
        hadoop.writeCorpusFile(
                "corpus/data",
                List.of("black coffee cup\t2000\t1\t1\t1", "black coffee cup\t2001\t1\t1\t1"));
        hadoop.with("mapreduce.job.reduces", "2");

        hadoop.run(countJob(), "corpus", "counts");
        hadoop.run(KnowledgeBase.jobNamed("join"), "counts", "joined");
        hadoop.run(KnowledgeBase.jobNamed("sort"), "joined", "output");

        assertEquals(List.of(), hadoop.readTextOutput("output"));
    }

    final void writeRealCorpusRowsInFourFiles() throws IOException {
        List<String> rows = readGzippedLines("/corpus-sample.tsv.gz");
        int rowsPerFile = rows.size() / 4 + 1; // File borders fall inside a trigram's rows.
        for (int start = 0; start < rows.size(); start += rowsPerFile) {
            hadoop.writeCorpusFile(
                    "corpus/data-" + start,
                    rows.subList(start, Math.min(start + rowsPerFile, rows.size())));
        }
    }

    private void assertOutput(List<String> trigrams, double[] probabilities) throws IOException {
        List<String> lines = hadoop.readTextOutput("output");
        assertEquals(trigrams, lines.stream().map(line -> line.split("\t")[0]).toList());
        for (int i = 0; i < probabilities.length; i++) {
            double actual = Double.parseDouble(lines.get(i).split("\t")[1]);
            assertEquals(probabilities[i], actual, probabilities[i] * 1e-12, lines.get(i));
        }
    }

    private static List<String> readGzippedLines(String resource) throws IOException {
        try (InputStream stream = new GZIPInputStream(open(resource))) {
            return lines(stream);
        }
    }

    private static List<String> readLines(String resource) throws IOException {
        try (InputStream stream = open(resource)) {
            return lines(stream);
        }
    }

    private static List<String> lines(InputStream stream) {
        return new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
                .lines()
                .toList();
    }

    private static InputStream open(String resource) {
        return PipelineTestCases.class.getResourceAsStream(resource);
    }
}
