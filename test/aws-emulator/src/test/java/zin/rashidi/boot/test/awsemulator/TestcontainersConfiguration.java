package zin.rashidi.boot.test.awsemulator;

import java.time.Duration;

import javax.sql.DataSource;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistrar;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.TlsTrustManagersProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.retries.api.BackoffStrategy;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.rds.model.CreateDbInstanceRequest;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesRequest;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    static final String BUCKET_NAME = "documents";
    static final String RDS_INSTANCE_ID = "documents-db";
    static final String RDS_DATABASE_NAME = "documents";
    static final String RDS_MASTER_USERNAME = "postgres";
    static final String RDS_MASTER_PASSWORD = "LocalTestPassword123!";

    record ProvisionedRdsEndpoint(int containerPort) {
    }

    @Bean
    AwsEmulatorContainer awsEmulatorContainer() {
        return new AwsEmulatorContainer();
    }

    @Bean
    TlsTrustManagersProvider awsEmulatorTrustManagersProvider(AwsEmulatorContainer emulator) {
        return emulator::getTrustManagers;
    }

    @Bean
    ProvisionedRdsEndpoint provisionedRdsEndpoint(AwsEmulatorContainer emulator) {
        return new ProvisionedRdsEndpoint(provisionAwsResources(emulator));
    }

    @Bean
    DataSource dataSource(AwsEmulatorContainer emulator, ProvisionedRdsEndpoint rdsEndpoint) {
        return new DriverManagerDataSource(
                emulator.getRdsJdbcUrl(RDS_DATABASE_NAME, rdsEndpoint.containerPort()),
                RDS_MASTER_USERNAME,
                RDS_MASTER_PASSWORD
        );
    }

    @Bean
    DynamicPropertyRegistrar awsEmulatorProperties(AwsEmulatorContainer emulator) {
        return registry -> {
            registry.add("aws.region", emulator::getRegion);
            registry.add("aws.endpoint", () -> emulator.getEndpoint().toString());
            registry.add("aws.access-key", emulator::getAccessKey);
            registry.add("aws.secret-key", emulator::getSecretKey);
            registry.add("aws.s3.bucket", () -> BUCKET_NAME);
            registry.add("aws.rds.db-instance-identifier", () -> RDS_INSTANCE_ID);
        };
    }

    private static int provisionAwsResources(AwsEmulatorContainer emulator) {
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(emulator.getAccessKey(), emulator.getSecretKey())
        );
        var region = Region.of(emulator.getRegion());

        try (var httpClient = UrlConnectionHttpClient.builder()
                .tlsTrustManagersProvider(emulator::getTrustManagers)
                .build();
             var s3Client = S3Client.builder()
                     .endpointOverride(emulator.getEndpoint())
                     .region(region)
                     .credentialsProvider(credentials)
                     .httpClient(httpClient)
                     .forcePathStyle(true)
                     .build();
             var rdsClient = RdsClient.builder()
                     .endpointOverride(emulator.getEndpoint())
                     .region(region)
                     .credentialsProvider(credentials)
                     .httpClient(httpClient)
                     .build()) {

            s3Client.createBucket(CreateBucketRequest.builder()
                    .bucket(BUCKET_NAME)
                    .build());

            rdsClient.createDBInstance(CreateDbInstanceRequest.builder()
                    .dbInstanceIdentifier(RDS_INSTANCE_ID)
                    .dbInstanceClass("db.t3.micro")
                    .engine("postgres")
                    .allocatedStorage(20)
                    .dbName(RDS_DATABASE_NAME)
                    .masterUsername(RDS_MASTER_USERNAME)
                    .masterUserPassword(RDS_MASTER_PASSWORD)
                    .build());

            var describeRequest = DescribeDbInstancesRequest.builder()
                    .dbInstanceIdentifier(RDS_INSTANCE_ID)
                    .build();

            rdsClient.waiter().waitUntilDBInstanceAvailable(
                    r -> r.dbInstanceIdentifier(RDS_INSTANCE_ID),
                    o -> o.backoffStrategyV2(BackoffStrategy.fixedDelay(Duration.ofMillis(100)))
            );

            return rdsClient.describeDBInstances(describeRequest)
                    .dbInstances()
                    .getFirst()
                    .endpoint()
                    .port();
        }
    }

}
