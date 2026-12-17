package zin.rashidi.boot.test.awsemulator;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.util.concurrent.Future;

import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;

import com.github.dockerjava.api.command.InspectContainerResponse;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;

public class AwsEmulatorContainer extends GenericContainer<AwsEmulatorContainer> {

    public static final String EMULATOR_VERSION = "1.0.1295";
    public static final int API_PORT = 9297;
    public static final int RDS_PORT = 5432;

    private static final String DEFAULT_REGION = "us-east-1";
    private static final String EMULATOR_STATE_DIR = "/home/emulator/.aws/emulator/" + API_PORT;
    private static final long MEMORY_LIMIT_BYTES = 2L * 1024 * 1024 * 1024;

    private String accessKey;
    private String secretKey;
    private TrustManager[] trustManagers;
    private Path caCertificatePath;

    public AwsEmulatorContainer() {
        super(buildImage());
        withExposedPorts(API_PORT, RDS_PORT);
        withEnv("EMULATOR_TELEMETRY", "off");
        withEnv("EMULATOR_LISTENER_PORT_RANGE", String.valueOf(RDS_PORT));
        withCreateContainerCmdModifier(cmd -> cmd.getHostConfig()
                .withMemory(MEMORY_LIMIT_BYTES)
                .withMemorySwap(MEMORY_LIMIT_BYTES));
        waitingFor(Wait.forHttp("/__admin/health")
                .forPort(API_PORT)
                .usingTls()
                .allowInsecure()
                .forStatusCode(200)
                .forResponsePredicate("ok"::equals));
    }

    private static Future<String> buildImage() {
        return new ImageFromDockerfile("localhost/aws-emulator:" + EMULATOR_VERSION, false)
                .withFileFromClasspath("Dockerfile", "aws-emulator/Dockerfile")
                .withBuildArg("EMULATOR_VERSION", EMULATOR_VERSION);
    }

    @Override
    protected void containerIsStarted(InspectContainerResponse containerInfo) {
        extractCredentials();
        extractCertificate();
    }

    private void extractCredentials() {
        String content = copyFileFromContainer(
                EMULATOR_STATE_DIR + "/emulator_credentials",
                stream -> new String(stream.readAllBytes(), StandardCharsets.UTF_8)
        );
        for (String line : content.lines().toList()) {
            String trimmed = line.trim();
            if (trimmed.startsWith("aws_access_key_id")) {
                this.accessKey = trimmed.substring(trimmed.indexOf('=') + 1).trim();
            } else if (trimmed.startsWith("aws_secret_access_key")) {
                this.secretKey = trimmed.substring(trimmed.indexOf('=') + 1).trim();
            }
        }
        if (this.accessKey == null || this.secretKey == null) {
            throw new IllegalStateException("Failed to extract SigV4 credentials from AWS Emulator container");
        }
    }

    private void extractCertificate() {
        byte[] pemBytes = copyFileFromContainer(
                EMULATOR_STATE_DIR + "/ca.pem",
                stream -> stream.readAllBytes()
        );
        try {
            Path tempCert = Files.createTempFile("aws-emulator-ca-", ".pem");
            Files.write(tempCert, pemBytes);
            tempCert.toFile().deleteOnExit();
            this.caCertificatePath = tempCert;

            var certificate = CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(pemBytes));
            var keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
            keyStore.load(null, null);
            keyStore.setCertificateEntry("aws-emulator", certificate);

            var trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagerFactory.init(keyStore);
            this.trustManagers = trustManagerFactory.getTrustManagers();
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to write AWS Emulator CA certificate", ex);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to initialize TrustManager for AWS Emulator CA certificate", ex);
        }
    }

    @Override
    public void stop() {
        super.stop();
        if (this.caCertificatePath != null) {
            try {
                Files.deleteIfExists(this.caCertificatePath);
            } catch (IOException ignored) {
                // Best-effort temporary file cleanup
            }
        }
    }

    public URI getEndpoint() {
        return URI.create("https://" + getHost() + ":" + getMappedPort(API_PORT));
    }

    public String getRegion() {
        return DEFAULT_REGION;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public TrustManager[] getTrustManagers() {
        return trustManagers.clone();
    }

    public Path getCaCertificatePath() {
        return caCertificatePath;
    }

    public String getRdsJdbcUrl(String databaseName, int containerPort) {
        return "jdbc:postgresql://" + getHost() + ":" + getMappedPort(containerPort) + "/" + databaseName
                + "?sslmode=verify-full&sslrootcert=" + caCertificatePath.toAbsolutePath()
                + "&assumeMinServerVersion=16.0&ApplicationName=";
    }

}
