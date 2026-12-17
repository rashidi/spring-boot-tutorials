package zin.rashidi.boot.test.awsemulator;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.servlet.client.RestTestClient;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import zin.rashidi.boot.test.awsemulator.database.DatabaseInstanceInfo;
import zin.rashidi.boot.test.awsemulator.document.CreateDocumentRequest;
import zin.rashidi.boot.test.awsemulator.document.DocumentSummary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;

@SpringBootTest(webEnvironment = RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(TestcontainersConfiguration.class)
@DisplayName("Given an AWS Emulator container with RDS for PostgreSQL and S3")
class AwsEmulatorIntegrationTests {

    @Autowired
    private RestTestClient restClient;

    @Autowired
    private S3Client s3Client;

    @Autowired
    private AwsEmulatorContainer emulator;

    @Nested
    @DisplayName("Given the provisioned Amazon RDS for PostgreSQL instance")
    class ProvisionedRdsInstance {

        @Test
        @DisplayName("When GET /api/database is called, Then RDS instance metadata reports postgres engine and available status")
        void describePrimaryInstance() {
            var info = restClient.get()
                    .uri("/api/database")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(DatabaseInstanceInfo.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(info).isNotNull();
            assertThat(info.identifier()).isEqualTo(TestcontainersConfiguration.RDS_INSTANCE_ID);
            assertThat(info.engine()).isEqualTo("postgres");
            assertThat(info.status()).isEqualTo("available");
            assertThat(info.dbName()).isEqualTo(TestcontainersConfiguration.RDS_DATABASE_NAME);
            assertThat(info.endpointAddress()).isNotBlank();
            assertThat(info.endpointPort()).isEqualTo(AwsEmulatorContainer.RDS_PORT);
        }

    }

    @Nested
    @DisplayName("Given a document archive backed by RDS for PostgreSQL and S3")
    class DocumentArchiveOperations {

        @Test
        @DisplayName("When POST /api/documents is called with a valid payload, Then status is 201 Created, metadata is persisted in RDS PostgreSQL, and content is stored in S3")
        void archiveAndRetrieveDocument() {
            var payload = new CreateDocumentRequest(
                    "Spring Boot Release Notes",
                    "text/plain",
                    "Hello from AWS Emulator S3 and RDS for PostgreSQL!"
            );

            var created = restClient.post()
                    .uri("/api/documents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .exchange()
                    .expectStatus().isCreated()
                    .expectHeader().exists("Location")
                    .expectBody(DocumentSummary.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(created).isNotNull();
            assertThat(created.id()).isPositive();
            assertThat(created.title()).isEqualTo("Spring Boot Release Notes");
            assertThat(created.contentType()).isEqualTo("text/plain");
            assertThat(created.s3Bucket()).isEqualTo(TestcontainersConfiguration.BUCKET_NAME);
            assertThat(created.s3Key()).startsWith("documents/").endsWith("-spring-boot-release-notes");
            assertThat(created.eTag()).isNotBlank();
            assertThat(created.sizeBytes()).isEqualTo(payload.content().getBytes(StandardCharsets.UTF_8).length);
            assertThat(created.createdAt()).isNotNull();

            var s3Content = s3Client.getObjectAsBytes(GetObjectRequest.builder()
                    .bucket(created.s3Bucket())
                    .key(created.s3Key())
                    .build()).asUtf8String();
            assertThat(s3Content).isEqualTo(payload.content());

            var fetched = restClient.get()
                    .uri("/api/documents/{id}", created.id())
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(DocumentSummary.class)
                    .returnResult()
                    .getResponseBody();
            assertThat(fetched).isEqualTo(created);

            var downloadedBytes = restClient.get()
                    .uri("/api/documents/{id}/content", created.id())
                    .exchange()
                    .expectStatus().isOk()
                    .expectHeader().contentType(MediaType.TEXT_PLAIN)
                    .expectBody(byte[].class)
                    .returnResult()
                    .getResponseBody();
            assertThat(new String(downloadedBytes, StandardCharsets.UTF_8)).isEqualTo(payload.content());

            var listed = restClient.get()
                    .uri("/api/documents")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody(new ParameterizedTypeReference<List<DocumentSummary>>() {})
                    .returnResult()
                    .getResponseBody();
            assertThat(listed).extracting(DocumentSummary::id).contains(created.id());
        }

        @Test
        @DisplayName("When DELETE /api/documents/{id} is called for an existing document, Then status is 204 No Content and both S3 object and RDS record are removed")
        void deleteDocumentRemovesS3ObjectAndRdsRecord() {
            var created = restClient.post()
                    .uri("/api/documents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new CreateDocumentRequest("Temporary Draft", "text/markdown", "# Draft"))
                    .exchange()
                    .expectStatus().isCreated()
                    .expectBody(DocumentSummary.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(created).isNotNull();

            restClient.delete()
                    .uri("/api/documents/{id}", created.id())
                    .exchange()
                    .expectStatus().isNoContent();

            restClient.get()
                    .uri("/api/documents/{id}", created.id())
                    .exchange()
                    .expectStatus().isNotFound();

            assertThatThrownBy(() -> s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(created.s3Bucket())
                    .key(created.s3Key())
                    .build()))
                    .isInstanceOf(NoSuchKeyException.class);
        }

        @Test
        @DisplayName("When GET /api/documents/{id} is called for a missing id, Then status is 404 Not Found with RFC 9457 Problem Details")
        void findMissingDocumentReturnsProblemDetail() {
            var problem = restClient.get()
                    .uri("/api/documents/{id}", 999_999L)
                    .exchange()
                    .expectStatus().isNotFound()
                    .expectBody(ProblemDetail.class)
                    .returnResult()
                    .getResponseBody();

            assertThat(problem).isNotNull();
            assertThat(problem.getTitle()).isEqualTo("Document Not Found");
            assertThat(problem.getDetail()).contains("999999");
        }

        @Test
        @DisplayName("When POST /api/documents is called with blank fields, Then status is 400 Bad Request")
        void createInvalidDocumentReturnsBadRequest() {
            restClient.post()
                    .uri("/api/documents")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new CreateDocumentRequest("", "text/plain", ""))
                    .exchange()
                    .expectStatus().isBadRequest();
        }

    }

    @Nested
    @DisplayName("Given AWS Emulator SigV4 request authentication")
    class SigV4Authentication {

        @Test
        @DisplayName("When an S3 request is signed with invalid credentials, Then AWS Emulator rejects it with HTTP 403")
        void rejectsInvalidSigV4Credentials() {
            try (var httpClient = UrlConnectionHttpClient.builder()
                    .tlsTrustManagersProvider(emulator::getTrustManagers)
                    .build();
                 var unauthorizedS3 = S3Client.builder()
                         .endpointOverride(emulator.getEndpoint())
                         .region(Region.of(emulator.getRegion()))
                         .credentialsProvider(StaticCredentialsProvider.create(
                                 AwsBasicCredentials.create("AKIAINVALIDKEY", "invalid-secret")))
                         .httpClient(httpClient)
                         .forcePathStyle(true)
                         .build()) {

                assertThatThrownBy(unauthorizedS3::listBuckets)
                        .isInstanceOf(S3Exception.class)
                        .satisfies(ex -> assertThat(((S3Exception) ex).statusCode()).isEqualTo(403));
            }
        }

    }

}
