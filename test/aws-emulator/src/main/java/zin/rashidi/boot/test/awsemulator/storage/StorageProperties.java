package zin.rashidi.boot.test.awsemulator.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.aws.s3")
record StorageProperties(String bucket) {
}
