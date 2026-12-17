package zin.rashidi.boot.test.awsemulator.aws;

import java.net.URI;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.TlsTrustManagersProvider;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Given AWS client configuration properties")
class AwsClientConfigurationTests {

    private final AwsClientConfiguration configuration = new AwsClientConfiguration();

    @Test
    @DisplayName("When endpoint and static credentials are omitted, Then default credentials and standard AWS endpoints are used")
    void configuresDefaultAwsClients() {
        var properties = new AwsProperties("us-east-1", null, null, null);
        var beanFactory = new StaticListableBeanFactory();

        try (var httpClient = configuration.awsSdkHttpClient(beanFactory.getBeanProvider(TlsTrustManagersProvider.class));
             var s3Client = configuration.s3Client(properties, configuration.awsCredentialsProvider(properties), httpClient);
             var rdsClient = configuration.rdsClient(properties, configuration.awsCredentialsProvider(properties), httpClient)) {

            assertThat(configuration.awsCredentialsProvider(properties)).isInstanceOf(DefaultCredentialsProvider.class);
            assertThat(s3Client.serviceClientConfiguration().endpointOverride()).isEmpty();
            assertThat(rdsClient.serviceClientConfiguration().endpointOverride()).isEmpty();
        }
    }

    @Test
    @DisplayName("When only an access key is provided without a secret key, Then default credentials provider is used")
    void fallsBackToDefaultCredentialsWhenSecretKeyMissing() {
        var properties = new AwsProperties("us-east-1", null, "EMULATORONLYKEY", null);

        assertThat(configuration.awsCredentialsProvider(properties)).isInstanceOf(DefaultCredentialsProvider.class);
    }

    @Test
    @DisplayName("When endpoint override and static credentials are configured, Then emulator endpoint and static credentials are used")
    void configuresEmulatorClients() {
        var endpoint = URI.create("https://127.0.0.1:9297");
        var properties = new AwsProperties("us-east-1", endpoint, "EMULATORKEY", "EMULATORSECRET");
        var beanFactory = new StaticListableBeanFactory();

        try (var httpClient = configuration.awsSdkHttpClient(beanFactory.getBeanProvider(TlsTrustManagersProvider.class));
             var s3Client = configuration.s3Client(properties, configuration.awsCredentialsProvider(properties), httpClient);
             var rdsClient = configuration.rdsClient(properties, configuration.awsCredentialsProvider(properties), httpClient)) {

            assertThat(configuration.awsCredentialsProvider(properties)).isInstanceOf(StaticCredentialsProvider.class);
            assertThat(s3Client.serviceClientConfiguration().endpointOverride()).contains(endpoint);
            assertThat(rdsClient.serviceClientConfiguration().endpointOverride()).contains(endpoint);
        }
    }

}
