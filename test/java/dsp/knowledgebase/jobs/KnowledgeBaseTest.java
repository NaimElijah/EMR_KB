package dsp.knowledgebase.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileNotFoundException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The command line that each EMR step calls. */
class KnowledgeBaseTest {

    @TempDir private Path folder;

    @Test
    void GivenJobNameAndSettingAndPaths_WhenRun_ThenJobUsesThem() throws Exception {
        LocalHadoop hadoop = new LocalHadoop(folder);
        hadoop.writeCorpusFile("corpus", List.of("black coffee cup\t2000\t5\t1\t1"));
        String[] arguments = {
            "count-pairs",
            "-D",
            "mapreduce.job.reduces=2",
            hadoop.path("corpus").toString(),
            hadoop.path("counts").toString()
        };

        int exitCode = KnowledgeBase.run(hadoop.configuration(), arguments);

        assertEquals(0, exitCode);
        assertEquals(2, hadoop.outputFiles("counts").size());
        assertTrue(Files.exists(folder.resolve("counts/_SUCCESS")));
    }

    @Test
    void GivenInputThatIsNotASequenceFile_WhenCountRuns_ThenExitCodeOneAndNoTotal()
            throws Exception {
        LocalHadoop hadoop = new LocalHadoop(folder);
        Files.writeString(folder.resolve("corpus"), "not a sequence file");

        int exitCode =
                KnowledgeBase.run(
                        hadoop.configuration(),
                        new String[] {
                            "count-pairs",
                            hadoop.path("corpus").toString(),
                            hadoop.path("counts").toString()
                        });

        assertEquals(1, exitCode);
        assertFalse(Files.exists(folder.resolve("counts/_corpus-total")));
    }

    /** EMR decides by the exit code of the process whether the next step may run. */
    @Test
    void GivenJobThatFails_WhenStartedAsAProcess_ThenProcessExitsWithOne() throws Exception {
        LocalHadoop hadoop = new LocalHadoop(folder);
        Files.writeString(folder.resolve("corpus"), "not a sequence file");
        Path log = folder.resolve("log");

        Process process =
                new ProcessBuilder(
                                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                                "-cp",
                                System.getProperty("java.class.path"),
                                KnowledgeBase.class.getName(),
                                "count-pairs",
                                "-D",
                                "hadoop.tmp.dir=" + folder.resolve("hadoop-tmp"),
                                hadoop.path("corpus").toString(),
                                hadoop.path("counts").toString())
                        .redirectErrorStream(true)
                        .redirectOutput(log.toFile())
                        .start();

        boolean ended = process.waitFor(2, TimeUnit.MINUTES);
        process.destroyForcibly(); // Does nothing if the process has ended.
        assertTrue(ended, "The process did not end");
        assertEquals(1, process.exitValue());
        String output = Files.readString(log);
        assertTrue(output.contains("not a SequenceFile"), output);
    }

    @Test
    void GivenNoArguments_WhenRun_ThenUsageInTheError() {
        assertUsageError();
    }

    @Test
    void GivenUnknownJob_WhenRun_ThenUsageInTheError() {
        assertUsageError("count-words", "in", "out");
    }

    @Test
    void GivenMissingOutputPath_WhenRun_ThenUsageInTheError() {
        assertUsageError("count-pairs", "in");
    }

    @ParameterizedTest
    @ValueSource(strings = {"count-pairs", "count-stripes", "join"})
    void GivenAggregationSettingThatIsNotTrueOrFalse_WhenRun_ThenRejectedBeforeTheJobStarts(
            String job) throws Exception {
        LocalHadoop hadoop = new LocalHadoop(folder);
        hadoop.writeCorpusFile("in", List.of("black coffee cup\t2000\t5\t1\t1"));
        String[] arguments = {
            job,
            "-D",
            KnowledgeBaseJob.LOCAL_AGGREGATION + "=off",
            hadoop.path("in").toString(),
            hadoop.path("out").toString()
        };

        IllegalArgumentException error =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> KnowledgeBase.run(hadoop.configuration(), arguments));

        assertTrue(error.getMessage().contains("off"), error.getMessage());
        assertFalse(Files.exists(folder.resolve("out")));
    }

    @Test
    void GivenCountsWithoutTheCorpusTotal_WhenJoinRuns_ThenFailsInsteadOfGuessing()
            throws Exception {
        LocalHadoop hadoop = new LocalHadoop(folder);
        Files.createDirectory(folder.resolve("counts"));

        assertThrows(
                FileNotFoundException.class,
                () ->
                        KnowledgeBase.run(
                                hadoop.configuration(),
                                new String[] {
                                    "join",
                                    hadoop.path("counts").toString(),
                                    hadoop.path("joined").toString()
                                }));
    }

    private void assertUsageError(String... arguments) {
        LocalHadoop hadoop = new LocalHadoop(folder);
        IllegalArgumentException error =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> KnowledgeBase.run(hadoop.configuration(), arguments));
        assertTrue(error.getMessage().contains("count-pairs"), error.getMessage());
    }
}
