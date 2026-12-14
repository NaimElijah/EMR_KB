package dsp.knowledgebase.cloud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.emr.EmrClient;
import software.amazon.awssdk.services.emr.model.EmrException;
import software.amazon.awssdk.services.emr.model.RunJobFlowRequest;
import software.amazon.awssdk.services.emr.model.RunJobFlowResponse;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Bucket;
import software.amazon.awssdk.services.s3.model.ListBucketsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Object;

/** What must stop a launch before anything is uploaded or paid for, and what happens otherwise. */
class ClusterLauncherTest {

    private static final String CORPUS = "s3://corpus/3gram/data";

    private static final List<String> UPLOAD_AND_START =
            List.of(
                    "upload knowledge-base.jar to our-bucket/full/knowledge-base.jar",
                    "start cluster");

    /** What the launcher did, in order. */
    private final List<String> actions = new ArrayList<>();

    private final FakeS3 s3 = new FakeS3();
    private final FakeEmr emr = new FakeEmr();

    private static ClusterPlan plan(String bucket, String corpus) {
        return ClusterPlan.fromArguments(new String[] {bucket, "full", corpus, "2", "pairs"});
    }

    @Test
    void GivenOwnBucketNewRunAndExistingCorpus_WhenLaunch_ThenJarUploadedBeforeOneClusterStarts() {
        String clusterId = ClusterLauncher.launch(plan("our-bucket", CORPUS), s3, emr);

        assertEquals("j-TEST", clusterId);
        assertEquals(UPLOAD_AND_START, actions);
    }

    @Test
    void GivenRunNameAlreadyUsed_WhenLaunch_ThenNothingUploadedOrStarted() {
        s3.objects = Set.of("corpus/3gram/data", "our-bucket/full/pairs/counts/part-r-00000");

        assertRejected(plan("our-bucket", CORPUS));
    }

    @Test
    void GivenOnlyARunWithALongerName_WhenLaunch_ThenNotMistakenForThisRun() {
        s3.objects = Set.of("corpus/3gram/data", "our-bucket/full-2/knowledge-base.jar");

        ClusterLauncher.launch(plan("our-bucket", CORPUS), s3, emr);

        assertEquals(UPLOAD_AND_START, actions);
    }

    @Test
    void GivenBucketOfAnotherAccount_WhenLaunch_ThenNothingUploadedOrStarted() {
        assertRejected(plan("someone-elses-bucket", CORPUS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"s3://corpus/3gram/typo", "s3://corpus/3gram/dat"})
    void GivenCorpusThatDoesNotExist_WhenLaunch_ThenNothingUploadedOrStarted(String corpus) {
        assertRejected(plan("our-bucket", corpus));
    }

    @ParameterizedTest
    @ValueSource(strings = {"s3://corpus/sample", "s3://corpus/sample/"})
    void GivenCorpusThatIsAFolder_WhenLaunch_ThenClusterStarted(String corpus) {
        s3.objects = Set.of("corpus/sample-old/part-0", "corpus/sample/part-0");

        ClusterLauncher.launch(plan("our-bucket", corpus), s3, emr);

        assertEquals(UPLOAD_AND_START, actions);
    }

    static List<SdkException> failuresThatMayLeaveAClusterRunning() {
        return List.of(
                SdkClientException.create("Read timed out"),
                EmrException.builder().statusCode(504).message("Gateway Timeout").build());
    }

    @ParameterizedTest
    @MethodSource("failuresThatMayLeaveAClusterRunning")
    void GivenNoClearAnswerFromEmr_WhenLaunch_ThenErrorSaysThatAClusterMayBeRunning(
            SdkException failure) {
        emr.failure = failure;

        IllegalStateException error =
                assertThrows(
                        IllegalStateException.class,
                        () -> ClusterLauncher.launch(plan("our-bucket", CORPUS), s3, emr));

        assertTrue(error.getMessage().contains("may be running"), error.getMessage());
    }

    @Test
    void GivenRequestThatEmrRejects_WhenLaunch_ThenItsOwnErrorIsShown() {
        emr.failure = EmrException.builder().statusCode(400).message("Invalid role").build();

        EmrException error =
                assertThrows(
                        EmrException.class,
                        () -> ClusterLauncher.launch(plan("our-bucket", CORPUS), s3, emr));

        assertTrue(error.getMessage().contains("Invalid role"), error.getMessage());
    }

    @Test
    void GivenRealEmrClient_WhenCreated_ThenItNeverSendsARequestTwice() {
        try (EmrClient client = ClusterLauncher.createEmrClient()) {
            int attempts =
                    client.serviceClientConfiguration()
                            .overrideConfiguration()
                            .retryStrategy()
                            .orElseThrow()
                            .maxAttempts();

            assertEquals(1, attempts);
        }
    }

    private void assertRejected(ClusterPlan plan) {
        assertThrows(IllegalArgumentException.class, () -> ClusterLauncher.launch(plan, s3, emr));
        assertEquals(List.of(), actions);
    }

    /** Holds object names only, as {@code bucket/key}. */
    private final class FakeS3 implements S3Client {

        private Set<String> objects = Set.of("corpus/3gram/data");

        @Override
        public ListBucketsResponse listBuckets() {
            return ListBucketsResponse.builder()
                    .buckets(Bucket.builder().name("our-bucket").build())
                    .build();
        }

        @Override
        public ListObjectsV2Response listObjectsV2(ListObjectsV2Request request) {
            String bucketFolder = request.bucket() + "/";
            List<S3Object> found =
                    objects.stream()
                            .filter(object -> object.startsWith(bucketFolder + request.prefix()))
                            .map(object -> object.substring(bucketFolder.length()))
                            .sorted()
                            .limit(request.maxKeys())
                            .map(key -> S3Object.builder().key(key).build())
                            .toList();
            return ListObjectsV2Response.builder().keyCount(found.size()).contents(found).build();
        }

        @Override
        public PutObjectResponse putObject(PutObjectRequest request, Path file) {
            actions.add(
                    "upload %s to %s/%s"
                            .formatted(file.getFileName(), request.bucket(), request.key()));
            return PutObjectResponse.builder().build();
        }

        @Override
        public String serviceName() {
            return SERVICE_NAME;
        }

        @Override
        public void close() {}
    }

    private final class FakeEmr implements EmrClient {

        private SdkException failure;

        @Override
        public RunJobFlowResponse runJobFlow(RunJobFlowRequest request) {
            if (failure != null) {
                throw failure;
            }
            actions.add("start cluster");
            return RunJobFlowResponse.builder().jobFlowId("j-TEST").build();
        }

        @Override
        public String serviceName() {
            return SERVICE_NAME;
        }

        @Override
        public void close() {}
    }
}
