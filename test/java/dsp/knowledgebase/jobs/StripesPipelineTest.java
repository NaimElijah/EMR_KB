package dsp.knowledgebase.jobs;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class StripesPipelineTest extends PipelineTestCases {

    @Override
    KnowledgeBaseJob countJob() {
        return KnowledgeBase.jobNamed("count-stripes");
    }

    @Override
    int distinctKeysInWorkedExample() {
        return 2; // word pairs
    }

    @Test
    void GivenRealCorpusRows_WhenPairsAndStripesRun_ThenOutputsAreIdentical() throws Exception {
        writeRealCorpusRowsInFourFiles();
        hadoop().with("mapreduce.job.reduces", "4");

        hadoop().run(KnowledgeBase.jobNamed("count-pairs"), "corpus", "pairs/counts");
        hadoop().run(KnowledgeBase.jobNamed("join"), "pairs/counts", "pairs/joined");
        hadoop().run(KnowledgeBase.jobNamed("sort"), "pairs/joined", "pairs/output");
        hadoop().with(KnowledgeBaseJob.LOCAL_AGGREGATION, "false");
        hadoop().run(KnowledgeBase.jobNamed("count-stripes"), "corpus", "stripes/counts");
        hadoop().run(KnowledgeBase.jobNamed("join"), "stripes/counts", "stripes/joined");
        hadoop().run(KnowledgeBase.jobNamed("sort"), "stripes/joined", "stripes/output");

        assertEquals(
                hadoop().readTextOutput("pairs/output"), hadoop().readTextOutput("stripes/output"));
    }
}
