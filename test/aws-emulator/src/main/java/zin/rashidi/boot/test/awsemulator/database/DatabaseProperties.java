package zin.rashidi.boot.test.awsemulator.database;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("aws.rds")
public record DatabaseProperties(String dbInstanceIdentifier) {
}
