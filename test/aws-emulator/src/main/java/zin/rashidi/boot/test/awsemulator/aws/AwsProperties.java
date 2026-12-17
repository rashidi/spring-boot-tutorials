package zin.rashidi.boot.test.awsemulator.aws;

import java.net.URI;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("aws")
public record AwsProperties(
        String region,
        URI endpoint,
        String accessKey,
        String secretKey
) {
}
