package zin.rashidi.boot.test.awsemulator.storage;

public record StoredObject(
        String bucket,
        String key,
        String eTag,
        long sizeBytes
) {
}
