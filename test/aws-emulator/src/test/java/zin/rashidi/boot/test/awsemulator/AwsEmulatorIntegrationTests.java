package zin.rashidi.boot.test.awsemulator;

import java.time.Duration;

import io.awspring.cloud.s3.S3Template;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;
import zin.rashidi.boot.test.awsemulator.archive.ArchivedDocument;
import zin.rashidi.boot.test.awsemulator.document.DocumentContent;
import zin.rashidi.boot.test.awsemulator.document.DocumentSubmission;
import zin.rashidi.boot.test.awsemulator.document.DocumentSummary;
import zin.rashidi.boot.test.awsemulator.document.DocumentUploadedEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = RANDOM_PORT)
@DisplayName("Given a document pipeline backed by Spring Cloud AWS S3 and SQS running on AWS Emulator")
class AwsEmulatorIntegrationTests {

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private S3Template s3Template;

    @Autowired
    private SqsTemplate sqsTemplate;

    @Autowired
    private AwsEmulatorContainer awsEmulator;

    @Value("${app.aws.s3.bucket}")
    private String bucket;

    @Value("${app.aws.sqs.queue}")
    private String queue;

    @Nested
    @DisplayName("Given a valid document submission")
    class DocumentUploadAndArchival {

        @Test
        @DisplayName("When POST /api/documents is called, Then the document is stored in S3 and archived asynchronously via SQS")
        void storesDocumentInS3AndArchivesViaSqs() {
            var submission = new DocumentSubmission(
                    "AWS Emulator Guide",
                    "Test Spring Cloud AWS S3 and SQS locally with Testcontainers"
            );

            var summary = restClient.post()
                    .uri("/api/documents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(submission)
                    .exchange()
                    .expectStatus().isAccepted()
                    .expectBody(DocumentSummary.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(summary).isNotNull();
            assertThat(summary.id()).isNotBlank();
            assertThat(summary.title()).isEqualTo("AWS Emulator Guide");
            assertThat(summary.storageKey()).isEqualTo("documents/" + summary.id() + ".json");
            assertThat(s3Template.objectExists(bucket, summary.storageKey())).isTrue();

            var stored = restClient.get()
                    .uri("/api/documents/{id}", summary.id())
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(DocumentContent.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(stored).isEqualTo(new DocumentContent(summary.id(), submission.title(), submission.content()));

            await().atMost(Duration.ofSeconds(15))
                    .pollInterval(Duration.ofMillis(250))
                    .untilAsserted(() -> {
                        var archived = restClient.get()
                                .uri("/api/archives/{id}", summary.id())
                                .exchange()
                                .expectStatus().isOk()
                                .expectBody(ArchivedDocument.class)
                                .returnResult()
                                .getResponseBody();

                        assertThat(archived).isEqualTo(new ArchivedDocument(summary.id(), "AWS Emulator Guide", 10));
                    });
        }

        @Test
        @DisplayName("When DELETE /api/documents/{id} is called for an archived document, Then status is 204 No Content and only the raw S3 object is removed")
        void deletesExistingDocumentFromS3() {
            var summary = restClient.post()
                    .uri("/api/documents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new DocumentSubmission("Temporary Note", "Remove after review"))
                    .exchange()
                    .expectStatus().isAccepted()
                    .expectBody(DocumentSummary.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(summary).isNotNull();

            await().atMost(Duration.ofSeconds(15))
                    .pollInterval(Duration.ofMillis(250))
                    .untilAsserted(() -> restClient.get()
                            .uri("/api/archives/{id}", summary.id())
                            .exchange()
                            .expectStatus().isOk());

            restClient.delete()
                    .uri("/api/documents/{id}", summary.id())
                    .exchange()
                    .expectStatus().isNoContent();

            assertThat(s3Template.objectExists(bucket, summary.storageKey())).isFalse();

            restClient.get()
                    .uri("/api/documents/{id}", summary.id())
                    .exchange()
                    .expectStatus().isNotFound();

            restClient.get()
                    .uri("/api/archives/{id}", summary.id())
                    .exchange()
                    .expectStatus().isOk();
        }

    }

    @Nested
    @DisplayName("Given missing resources or invalid inputs")
    class ValidationAndMissingResources {

        @Test
        @DisplayName("When POST /api/documents is called with blank fields, Then status is 400 Bad Request with RFC 9457 ProblemDetail")
        void rejectsInvalidSubmission() {
            restClient.post()
                    .uri("/api/documents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new DocumentSubmission(" ", ""))
                    .exchange()
                    .expectStatus().isBadRequest()
                    .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON);
        }

        @Test
        @DisplayName("When GET or DELETE targets a missing document or archive, Then status is 404 Not Found")
        void returnsNotFoundForMissingResources() {
            restClient.get()
                    .uri("/api/documents/{id}", "missing-document")
                    .exchange()
                    .expectStatus().isNotFound();

            restClient.delete()
                    .uri("/api/documents/{id}", "missing-document")
                    .exchange()
                    .expectStatus().isNotFound();

            restClient.get()
                    .uri("/api/archives/{id}", "missing-archive")
                    .exchange()
                    .expectStatus().isNotFound();
        }

        @Test
        @DisplayName("When an SQS event references a nonexistent S3 object, Then the listener ignores it without creating an archive")
        void ignoresEventForMissingS3Object() {
            var orphanId = "orphan-doc";
            sqsTemplate.send(queue, new DocumentUploadedEvent(orphanId, "documents/" + orphanId + ".json"));

            await().during(Duration.ofSeconds(2))
                    .atMost(Duration.ofSeconds(4))
                    .untilAsserted(() -> assertThat(s3Template.objectExists(bucket, "archives/" + orphanId + ".json")).isFalse());
        }

        @Test
        @DisplayName("When S3 documents have null or blank content and SQS events arrive, Then they are archived with zero word count")
        void archivesNullAndBlankContentWithZeroWordCount() {
            var nullDoc = new DocumentContent("null-content-doc", "Empty Payload", null);
            var blankDoc = new DocumentContent("blank-content-doc", "Whitespace Payload", "   \t\n  ");
            var nullKey = "documents/" + nullDoc.id() + ".json";
            var blankKey = "documents/" + blankDoc.id() + ".json";

            s3Template.store(bucket, nullKey, nullDoc);
            s3Template.store(bucket, blankKey, blankDoc);
            sqsTemplate.send(queue, new DocumentUploadedEvent(nullDoc.id(), nullKey));
            sqsTemplate.send(queue, new DocumentUploadedEvent(blankDoc.id(), blankKey));

            await().atMost(Duration.ofSeconds(15))
                    .pollInterval(Duration.ofMillis(250))
                    .untilAsserted(() -> {
                        var archivedNull = restClient.get()
                                .uri("/api/archives/{id}", nullDoc.id())
                                .exchange()
                                .expectStatus().isOk()
                                .expectBody(ArchivedDocument.class)
                                .returnResult()
                                .getResponseBody();
                        var archivedBlank = restClient.get()
                                .uri("/api/archives/{id}", blankDoc.id())
                                .exchange()
                                .expectStatus().isOk()
                                .expectBody(ArchivedDocument.class)
                                .returnResult()
                                .getResponseBody();

                        assertThat(archivedNull).isEqualTo(new ArchivedDocument(nullDoc.id(), "Empty Payload", 0));
                        assertThat(archivedBlank).isEqualTo(new ArchivedDocument(blankDoc.id(), "Whitespace Payload", 0));
                    });
        }

    }

    @Nested
    @DisplayName("Given AWS Emulator enforces SigV4 request signing over HTTPS")
    class AuthenticationEnforcement {

        @Test
        @DisplayName("When an S3 request is signed with invalid credentials, Then AWS Emulator rejects it with 403 AccessDenied")
        void rejectsRequestsWithInvalidCredentials() {
            try (var invalidClient = S3Client.builder()
                    .endpointOverride(awsEmulator.getEndpoint())
                    .region(Region.of(awsEmulator.getRegion()))
                    .forcePathStyle(true)
                    .credentialsProvider(StaticCredentialsProvider.create(
                            AwsBasicCredentials.create("INVALIDACCESSKEY0000", "invalid-secret-key")
                    ))
                    .httpClient(Apache5HttpClient.builder()
                            .tlsTrustManagersProvider(awsEmulator::getTrustManagers)
                            .build())
                    .build()) {

                assertThatThrownBy(invalidClient::listBuckets)
                        .isInstanceOf(S3Exception.class)
                        .satisfies(ex -> assertThat(((S3Exception) ex).statusCode()).isEqualTo(403));
            }
        }

    }

}
