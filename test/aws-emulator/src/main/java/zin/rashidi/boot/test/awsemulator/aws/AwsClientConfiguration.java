package zin.rashidi.boot.test.awsemulator.aws;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.SdkHttpClient;
import software.amazon.awssdk.http.TlsTrustManagersProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration(proxyBeanMethods = false)
class AwsClientConfiguration {

    @Bean
    SdkHttpClient awsSdkHttpClient(ObjectProvider<TlsTrustManagersProvider> trustManagersProvider) {
        var builder = UrlConnectionHttpClient.builder();
        trustManagersProvider.ifAvailable(builder::tlsTrustManagersProvider);
        return builder.build();
    }

    @Bean
    AwsCredentialsProvider awsCredentialsProvider(AwsProperties properties) {
        if (properties.accessKey() != null && properties.secretKey() != null) {
            return StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())
            );
        }
        return DefaultCredentialsProvider.builder().build();
    }

    @Bean
    S3Client s3Client(
            AwsProperties properties,
            AwsCredentialsProvider credentialsProvider,
            SdkHttpClient httpClient
    ) {
        var builder = S3Client.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentialsProvider)
                .httpClient(httpClient);

        if (properties.endpoint() != null) {
            builder.endpointOverride(properties.endpoint()).forcePathStyle(true);
        }

        return builder.build();
    }

    @Bean
    RdsClient rdsClient(
            AwsProperties properties,
            AwsCredentialsProvider credentialsProvider,
            SdkHttpClient httpClient
    ) {
        var builder = RdsClient.builder()
                .region(Region.of(properties.region()))
                .credentialsProvider(credentialsProvider)
                .httpClient(httpClient);

        if (properties.endpoint() != null) {
            builder.endpointOverride(properties.endpoint());
        }

        return builder.build();
    }

}
