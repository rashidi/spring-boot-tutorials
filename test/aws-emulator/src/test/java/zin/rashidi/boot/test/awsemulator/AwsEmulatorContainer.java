package zin.rashidi.boot.test.awsemulator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;

import com.github.dockerjava.api.command.InspectContainerResponse;
import com.github.dockerjava.api.exception.NotFoundException;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.utility.DockerImageName;

public class AwsEmulatorContainer extends GenericContainer<AwsEmulatorContainer> {

    public static final int DEFAULT_PORT = 9297;
    public static final String DEFAULT_IMAGE = "aws-emulator-tutorial:lts";

    private static final String DEFAULT_REGION = "us-east-1";
    private static final String EMULATOR_STATE_DIR = "/home/emulator/.aws/emulator/" + DEFAULT_PORT;
    private static final long MEMORY_LIMIT_BYTES = 2L * 1024 * 1024 * 1024;

    private String accessKey;
    private String secretKey;
    private TrustManager[] trustManagers;

    public AwsEmulatorContainer() {
        super(resolveImage());
        configureContainer();
    }

    public AwsEmulatorContainer(DockerImageName imageName) {
        super(imageName);
        configureContainer();
    }

    @Override
    protected void containerIsStarted(InspectContainerResponse containerInfo) {
        super.containerIsStarted(containerInfo);
        loadCredentials();
        loadTrustManagers();
    }

    public URI getEndpoint() {
        var host = getHost();
        if ("localhost".equalsIgnoreCase(host)) {
            host = "127.0.0.1";
        }
        return URI.create("https://" + host + ":" + getMappedPort(DEFAULT_PORT));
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

    private void configureContainer() {
        withExposedPorts(DEFAULT_PORT);
        withCommand("--port", String.valueOf(DEFAULT_PORT), "--telemetry", "off");
        withCreateContainerCmdModifier(cmd -> cmd.getHostConfig()
                .withMemory(MEMORY_LIMIT_BYTES)
                .withMemorySwap(MEMORY_LIMIT_BYTES));
        waitingFor(Wait.forLogMessage(".*emulator server information.*", 1));
    }

    private void loadCredentials() {
        var credentialsFile = copyFileFromContainer(
                EMULATOR_STATE_DIR + "/emulator_credentials",
                inputStream -> new String(inputStream.readAllBytes(), StandardCharsets.UTF_8)
        );
        if (credentialsFile == null) {
            throw new IllegalStateException("Failed to copy credentials file from AWS Emulator container");
        }
        for (var line : credentialsFile.lines().toList()) {
            var trimmed = line.trim();
            if (trimmed.startsWith("aws_access_key_id")) {
                this.accessKey = trimmed.substring(trimmed.indexOf('=') + 1).trim();
            } else if (trimmed.startsWith("aws_secret_access_key")) {
                this.secretKey = trimmed.substring(trimmed.indexOf('=') + 1).trim();
            }
        }
        if (this.accessKey == null || this.secretKey == null) {
            throw new IllegalStateException("Failed to read generated credentials from AWS Emulator container");
        }
    }

    private void loadTrustManagers() {
        this.trustManagers = copyFileFromContainer(
                EMULATOR_STATE_DIR + "/truststore.p12",
                inputStream -> {
                    try {
                        var keyStore = KeyStore.getInstance("PKCS12");
                        keyStore.load(inputStream, null);
                        var factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                        factory.init(keyStore);
                        return factory.getTrustManagers();
                    } catch (GeneralSecurityException ex) {
                        throw new IllegalStateException("Failed to load AWS Emulator PKCS12 truststore", ex);
                    } catch (IOException ex) {
                        throw new UncheckedIOException("Failed to read AWS Emulator PKCS12 truststore", ex);
                    }
                }
        );
        if (this.trustManagers == null) {
            throw new IllegalStateException("Failed to copy truststore file from AWS Emulator container");
        }
    }

    private static Future<String> resolveImage() {
        try {
            DockerClientFactory.instance().client().inspectImageCmd(DEFAULT_IMAGE).exec();
            return CompletableFuture.completedFuture(DEFAULT_IMAGE);
        } catch (NotFoundException ex) {
            return new ImageFromDockerfile(DEFAULT_IMAGE, false)
                    .withFileFromClasspath("Dockerfile", "aws-emulator/Dockerfile")
                    .withBuildArg("RPM_ARCH", resolveRpmArch());
        }
    }

    private static String resolveRpmArch() {
        var arch = System.getProperty("os.arch", "amd64").toLowerCase(Locale.ROOT);
        return (arch.contains("aarch64") || arch.contains("arm64")) ? "aarch64" : "x86_64";
    }

}
