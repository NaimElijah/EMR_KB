package dsp.knowledgebase.jobs;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.Path;
import org.apache.hadoop.io.LongWritable;
import org.apache.hadoop.io.SequenceFile;
import org.apache.hadoop.io.Text;
import org.apache.hadoop.mapreduce.Counter;
import org.apache.hadoop.mapreduce.Job;
import org.apache.hadoop.mapreduce.TaskCounter;

/** Runs the jobs in Hadoop's local mode, inside one folder of the local disk. */
final class LocalHadoop {

    private final java.nio.file.Path folder;
    private final Configuration configuration = new Configuration();

    LocalHadoop(java.nio.file.Path folder) {
        this.folder = folder;
        configuration.set("hadoop.tmp.dir", folder.resolve("hadoop-tmp").toString());
    }

    LocalHadoop with(String setting, String value) {
        configuration.set(setting, value);
        return this;
    }

    Configuration configuration() {
        return configuration;
    }

    Path path(String name) {
        return new Path(folder.resolve(name).toUri());
    }

    /** Writes rows in the format of the real corpus: a sequence file of row number and row. */
    void writeCorpusFile(String name, List<String> rows) throws IOException {
        try (SequenceFile.Writer writer =
                SequenceFile.createWriter(
                        configuration,
                        SequenceFile.Writer.file(path(name)),
                        SequenceFile.Writer.keyClass(LongWritable.class),
                        SequenceFile.Writer.valueClass(Text.class))) {
            for (int i = 0; i < rows.size(); i++) {
                writer.append(new LongWritable(i), new Text(rows.get(i)));
            }
        }
    }

    Job run(KnowledgeBaseJob job, String input, String output) throws Exception {
        job.setConf(new Configuration(configuration));
        Job finished = job.run(path(input), path(output));
        if (!finished.isSuccessful()) {
            throw new IllegalStateException(finished.getJobName() + " failed");
        }
        return finished;
    }

    /** All output lines, reading the files of the reducers in order. */
    List<String> readTextOutput(String name) throws IOException {
        List<String> lines = new ArrayList<>();
        for (java.nio.file.Path file : outputFiles(name)) {
            lines.addAll(Files.readAllLines(file, StandardCharsets.UTF_8));
        }
        return lines;
    }

    List<java.nio.file.Path> outputFiles(String name) throws IOException {
        try (Stream<java.nio.file.Path> files = Files.list(folder.resolve(name))) {
            return files.filter(file -> file.getFileName().toString().startsWith("part-"))
                    .sorted()
                    .toList();
        }
    }

    static long count(Job job, Enum<?> counter) throws IOException {
        Counter found = job.getCounters().findCounter(counter);
        return found.getValue();
    }

    /** Records that the mappers of {@code job} sent to its reducers. */
    static long recordsSentToReducers(Job job) throws IOException {
        return count(job, TaskCounter.REDUCE_INPUT_RECORDS);
    }
}
