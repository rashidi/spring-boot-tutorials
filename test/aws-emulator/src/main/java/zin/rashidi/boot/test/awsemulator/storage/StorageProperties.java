package zin.rashidi.boot.test.awsemulator.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("aws.s3")
public record StorageProperties(String bucket) {
}
