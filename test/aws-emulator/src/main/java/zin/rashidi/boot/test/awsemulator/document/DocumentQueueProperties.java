package zin.rashidi.boot.test.awsemulator.document;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.aws.sqs")
record DocumentQueueProperties(String queue) {
}
