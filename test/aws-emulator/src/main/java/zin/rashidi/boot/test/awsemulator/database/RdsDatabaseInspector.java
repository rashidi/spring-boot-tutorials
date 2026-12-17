package zin.rashidi.boot.test.awsemulator.database;

import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.rds.RdsClient;
import software.amazon.awssdk.services.rds.model.DescribeDbInstancesRequest;

@Service
class RdsDatabaseInspector implements DatabaseInspector {

    private final RdsClient rdsClient;
    private final DatabaseProperties properties;

    RdsDatabaseInspector(RdsClient rdsClient, DatabaseProperties properties) {
        this.rdsClient = rdsClient;
        this.properties = properties;
    }

    @Override
    public DatabaseInstanceInfo describePrimaryInstance() {
        var response = rdsClient.describeDBInstances(
                DescribeDbInstancesRequest.builder()
                        .dbInstanceIdentifier(properties.dbInstanceIdentifier())
                        .build()
        );
        var instance = response.dbInstances().getFirst();
        var endpoint = instance.endpoint();

        return new DatabaseInstanceInfo(
                instance.dbInstanceIdentifier(),
                instance.engine(),
                instance.engineVersion(),
                instance.dbInstanceStatus(),
                instance.dbName(),
                endpoint.address(),
                endpoint.port()
        );
    }

}
