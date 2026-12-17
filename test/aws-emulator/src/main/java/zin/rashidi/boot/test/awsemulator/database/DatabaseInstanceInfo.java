package zin.rashidi.boot.test.awsemulator.database;

public record DatabaseInstanceInfo(
        String identifier,
        String engine,
        String engineVersion,
        String status,
        String dbName,
        String endpointAddress,
        int endpointPort
) {
}
