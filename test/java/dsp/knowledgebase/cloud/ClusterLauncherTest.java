package dsp.knowledgebase.cloud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.emr.EmrClient;
import software.amazon.awssdk.services.emr.model.RunJobFlowRequest;
import software.amazon.awssdk.services.emr.model.RunJobFlowResponse;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Bucket;
import software.amazon.awssdk.services.s3.model.ListBucketsResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

/** The checks that must stop a launch before anything is uploaded or paid for. */
class ClusterLauncherTest {

    private static final String CORPUS = "s3://corpus/3gram/data";

    private final FakeS3 s3 = new FakeS3();
    private final FakeEmr emr = new FakeEmr();

    private static ClusterPlan plan(String bucket, String corpus) {
        return ClusterPlan.fromArguments(new String[] {bucket, "full", corpus, "2", "pairs"});
    }

    @Test
    void GivenOwnBucketNewRunAndExistingCorpus_WhenLaunch_ThenJarUploadedAndOneClusterStarted() {
        String clusterId = ClusterLauncher.launch(plan("our-bucket", CORPUS), s3, emr);

        assertEquals("j-TEST", clusterId);
        assertEquals(List.of("our-bucket/full/knowledge-base.jar"), s3.uploads);
        assertEquals(1, emr.requests.size());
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

        assertEquals(1, emr.requests.size());
    }

    @Test
    void GivenBucketOfAnotherAccount_WhenLaunch_ThenNothingUploadedOrStarted() {
        assertRejected(plan("someone-elses-bucket", CORPUS));
    }

    @Test
    void GivenCorpusThatDoesNotExist_WhenLaunch_ThenNothingUploadedOrStarted() {
        assertRejected(plan("our-bucket", "s3://corpus/3gram/typo"));
    }

    private void assertRejected(ClusterPlan plan) {
        assertThrows(IllegalArgumentException.class, () -> ClusterLauncher.launch(plan, s3, emr));
        assertEquals(List.of(), s3.uploads);
        assertEquals(List.of(), emr.requests);
    }

    /** Holds object names only, as {@code bucket/key}. */
    private static final class FakeS3 implements S3Client {

        private Set<String> objects = Set.of("corpus/3gram/data");
        private final List<String> uploads = new ArrayList<>();

        @Override
        public ListBucketsResponse listBuckets() {
            return ListBucketsResponse.builder()
                    .buckets(Bucket.builder().name("our-bucket").build())
                    .build();
        }

        @Override
        public ListObjectsV2Response listObjectsV2(ListObjectsV2Request request) {
            String prefix = request.bucket() + "/" + request.prefix();
            long found = objects.stream().filter(object -> object.startsWith(prefix)).count();
            return ListObjectsV2Response.builder().keyCount((int) found).build();
        }

        @Override
        public PutObjectResponse putObject(PutObjectRequest request, Path file) {
            uploads.add(request.bucket() + "/" + request.key());
            return PutObjectResponse.builder().build();
        }

        @Override
        public String serviceName() {
            return SERVICE_NAME;
        }

        @Override
        public void close() {}
    }

    private static final class FakeEmr implements EmrClient {

        private final List<RunJobFlowRequest> requests = new ArrayList<>();

        @Override
        public RunJobFlowResponse runJobFlow(RunJobFlowRequest request) {
            requests.add(request);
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
