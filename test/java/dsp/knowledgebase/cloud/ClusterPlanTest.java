package dsp.knowledgebase.cloud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dsp.knowledgebase.jobs.KnowledgeBase;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import software.amazon.awssdk.services.emr.model.ActionOnFailure;
import software.amazon.awssdk.services.emr.model.RunJobFlowRequest;
import software.amazon.awssdk.services.emr.model.StepConfig;

/** What we ask EMR to start. A mistake here costs money, so it is checked without calling AWS. */
class ClusterPlanTest {

    private static final String CORPUS = "s3://corpus/data";

    private static ClusterPlan plan(String... arguments) {
        return ClusterPlan.fromArguments(arguments);
    }

    private static List<String> argumentsOfStep(RunJobFlowRequest request, int index) {
        return request.steps().get(index).hadoopJarStep().args();
    }

    @Test
    void GivenPairs_WhenToRequest_ThenCountJoinAndSortReadEachOthersOutput() {
        RunJobFlowRequest request = plan("our-bucket", "small", CORPUS, "2", "pairs").toRequest();

        assertEquals(
                List.of("pairs: count", "pairs: join", "pairs: sort"),
                request.steps().stream().map(StepConfig::name).toList());
        assertEquals(
                List.of(
                        "count-pairs",
                        "-D",
                        "mapreduce.job.reduces=4",
                        "-D",
                        "knowledgebase.local.aggregation=true",
                        "-D",
                        "mapreduce.input.fileinputformat.split.minsize=268435456",
                        "-D",
                        "mapreduce.job.reduce.slowstart.completedmaps=1.0",
                        CORPUS,
                        "s3://our-bucket/small/pairs/counts"),
                argumentsOfStep(request, 0));
        assertEquals(
                List.of(
                        "join",
                        "-D",
                        "mapreduce.job.reduces=4",
                        "-D",
                        "knowledgebase.local.aggregation=true",
                        "s3://our-bucket/small/pairs/counts",
                        "s3://our-bucket/small/pairs/joined"),
                argumentsOfStep(request, 1));
        assertEquals(
                List.of(
                        "sort",
                        "-D",
                        "mapreduce.job.reduces=4",
                        "s3://our-bucket/small/pairs/joined",
                        "s3://our-bucket/small/pairs/output"),
                argumentsOfStep(request, 2));
    }

    @Test
    void GivenSeveralVersions_WhenToRequest_ThenEachHasItsOwnStepsSettingAndFolder() {
        RunJobFlowRequest request =
                plan("our-bucket", "full", CORPUS, "2", "stripes", "stripes-no-aggregation")
                        .toRequest();

        assertEquals(6, request.steps().size());
        List<String> withoutAggregation = argumentsOfStep(request, 3);
        assertEquals("count-stripes", withoutAggregation.get(0));
        assertTrue(withoutAggregation.contains("knowledgebase.local.aggregation=false"));
        assertTrue(
                withoutAggregation.contains("s3://our-bucket/full/stripes-no-aggregation/counts"));
        assertTrue(argumentsOfStep(request, 4).contains("knowledgebase.local.aggregation=false"));
    }

    @ParameterizedTest
    @CsvSource({
        "pairs, count-pairs, true",
        "pairs-no-aggregation, count-pairs, false",
        "stripes, count-stripes, true",
        "stripes-no-aggregation, count-stripes, false"
    })
    void GivenEachVersion_WhenToRequest_ThenItsCountJobSettingAndFolder(
            String version, String countJob, boolean localAggregation) {
        List<String> countArguments =
                argumentsOfStep(plan("our-bucket", "full", CORPUS, "2", version).toRequest(), 0);

        assertEquals(countJob, countArguments.get(0));
        assertTrue(countArguments.contains("knowledgebase.local.aggregation=" + localAggregation));
        assertTrue(countArguments.contains("s3://our-bucket/full/" + version + "/counts"));
    }

    @Test
    void GivenAnyPlan_WhenToRequest_ThenStepsRunTheUploadedJarOnTheCheapMachines() {
        ClusterPlan plan = plan("our-bucket", "small", CORPUS, "2", "pairs");

        RunJobFlowRequest request = plan.toRequest();

        for (StepConfig step : request.steps()) {
            assertEquals("s3://our-bucket/" + plan.jarKey(), step.hadoopJarStep().jar());
            assertEquals(KnowledgeBase.class.getName(), step.hadoopJarStep().mainClass());
        }
        assertEquals("emr-7.14.0", request.releaseLabel());
        assertEquals("m4.large", request.instances().masterInstanceType());
        assertEquals("m4.large", request.instances().slaveInstanceType());
    }

    @Test
    void GivenAnyPlan_WhenToRequest_ThenLogsAreKeptAndTheDefaultRolesAndZoneAreUsed() {
        RunJobFlowRequest request = plan("our-bucket", "small", CORPUS, "2", "pairs").toRequest();

        assertEquals("s3://our-bucket/small/logs/", request.logUri());
        assertEquals("EMR_DefaultRole", request.serviceRole());
        assertEquals("EMR_EC2_DefaultRole", request.jobFlowRole());
        assertEquals("us-east-1a", request.instances().placement().availabilityZone());
    }

    @Test
    void GivenAnyPlan_WhenToRequest_ThenClusterShutsItselfDownOnSuccessAndOnFailure() {
        RunJobFlowRequest request = plan("our-bucket", "small", CORPUS, "2", "pairs").toRequest();

        assertFalse(request.instances().keepJobFlowAliveWhenNoSteps());
        assertFalse(request.instances().terminationProtected());
        assertTrue(
                request.steps().stream()
                        .allMatch(s -> s.actionOnFailure() == ActionOnFailure.TERMINATE_CLUSTER));
    }

    @Test
    void GivenMostWorkersTheLabAllows_WhenToRequest_ThenNineInstancesWithThePrimaryNode() {
        RunJobFlowRequest request = plan("our-bucket", "full", CORPUS, "8", "pairs").toRequest();

        assertEquals(9, request.instances().instanceCount());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "9", "-1", "many"})
    void GivenWorkersOutsideTheLabLimit_WhenFromArguments_ThenRejected(String workers) {
        assertThrows(
                IllegalArgumentException.class,
                () -> plan("our-bucket", "small", CORPUS, workers, "pairs"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"corpus/data", "s3://", "s3://corpus", "s3://corpus/", "/data"})
    void GivenCorpusThatIsNotAnS3Path_WhenFromArguments_ThenRejected(String corpus) {
        assertThrows(
                IllegalArgumentException.class,
                () -> plan("our-bucket", "small", corpus, "2", "pairs"));
    }

    @Test
    void GivenCorpusPath_WhenSplit_ThenBucketAndKey() {
        ClusterPlan plan = plan("our-bucket", "small", "s3://corpus/3gram/data", "2", "pairs");

        assertEquals("corpus", plan.corpusBucket());
        assertEquals("3gram/data", plan.corpusKey());
    }

    @Test
    void GivenUnknownVersion_WhenFromArguments_ThenErrorListsTheKnownOnes() {
        IllegalArgumentException error =
                assertThrows(
                        IllegalArgumentException.class,
                        () -> plan("our-bucket", "small", CORPUS, "2", "triples"));

        assertTrue(error.getMessage().contains("stripes-no-aggregation"), error.getMessage());
    }

    @Test
    void GivenSameVersionTwice_WhenFromArguments_ThenRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> plan("our-bucket", "small", CORPUS, "2", "pairs", "pairs"));
    }

    @Test
    void GivenNoVersion_WhenFromArguments_ThenRejected() {
        assertThrows(
                IllegalArgumentException.class, () -> plan("our-bucket", "small", CORPUS, "2"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "a/b", "with space", "../up"})
    void GivenRunNameThatIsNotOneFolder_WhenFromArguments_ThenRejected(String runName) {
        assertThrows(
                IllegalArgumentException.class,
                () -> plan("our-bucket", runName, CORPUS, "2", "pairs"));
    }
}
