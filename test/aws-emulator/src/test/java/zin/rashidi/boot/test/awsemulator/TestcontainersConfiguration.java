package zin.rashidi.boot.test.awsemulator;

import io.awspring.cloud.autoconfigure.s3.S3ClientCustomizer;
import io.awspring.cloud.autoconfigure.sqs.SqsAsyncClientCustomizer;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import software.amazon.awssdk.http.apache5.Apache5HttpClient;
import software.amazon.awssdk.http.nio.netty.NettyNioAsyncHttpClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sqs.SqsAsyncClient;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    AwsEmulatorContainer awsEmulatorContainer() {
        return new AwsEmulatorContainer();
    }

    @Bean
    DynamicPropertyRegistrar awsEmulatorProperties(AwsEmulatorContainer emulator) {
        return registry -> {
            registry.add("spring.cloud.aws.endpoint", () -> emulator.getEndpoint().toString());
            registry.add("spring.cloud.aws.region.static", emulator::getRegion);
            registry.add("spring.cloud.aws.credentials.access-key", emulator::getAccessKey);
            registry.add("spring.cloud.aws.credentials.secret-key", emulator::getSecretKey);
            registry.add("spring.cloud.aws.s3.path-style-access-enabled", () -> "true");
        };
    }

    @Bean
    S3ClientCustomizer awsEmulatorS3ClientCustomizer(AwsEmulatorContainer emulator) {
        return builder -> builder.httpClient(
                Apache5HttpClient.builder()
                        .tlsTrustManagersProvider(emulator::getTrustManagers)
                        .build()
        );
    }

    @Bean
    SqsAsyncClientCustomizer awsEmulatorSqsAsyncClientCustomizer(AwsEmulatorContainer emulator) {
        return builder -> builder.httpClient(
                NettyNioAsyncHttpClient.builder()
                        .tlsTrustManagersProvider(emulator::getTrustManagers)
                        .build()
        );
    }

    @Bean
    InitializingBean awsEmulatorResourceInitializer(
            S3Client s3Client,
            SqsAsyncClient sqsAsyncClient,
            @Value("${app.aws.s3.bucket}") String bucket,
            @Value("${app.aws.sqs.queue}") String queue
    ) {
        return () -> {
            var bucketExists = s3Client.listBuckets().buckets().stream()
                    .anyMatch(existing -> existing.name().equals(bucket));
            if (!bucketExists) {
                s3Client.createBucket(request -> request.bucket(bucket));
            }
            sqsAsyncClient.createQueue(request -> request.queueName(queue)).join();
        };
    }

}
