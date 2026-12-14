package dsp.knowledgebase.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CorpusTotalTest {

    @TempDir private Path folder;

    @Test
    void GivenTotalAboveTheIntRange_WhenSavedAndLoaded_ThenUnchanged() throws IOException {
        LocalHadoop hadoop = new LocalHadoop(folder);
        long total = 5_000_000_000L;

        CorpusTotal.save(total, hadoop.path("."), hadoop.configuration());

        assertEquals(total, CorpusTotal.load(hadoop.path("."), hadoop.configuration()));
    }
}
