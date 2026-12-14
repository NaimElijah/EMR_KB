package dsp.knowledgebase.jobs;

class PairsPipelineTest extends PipelineTestCases {

    @Override
    KnowledgeBaseJob countJob() {
        return KnowledgeBase.jobNamed("count-pairs");
    }

    @Override
    int distinctKeysInWorkedExample() {
        return 5; // trigrams
    }
}
