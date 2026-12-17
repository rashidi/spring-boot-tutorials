package zin.rashidi.boot.test.awsemulator.document;

import java.time.Instant;

public record DocumentSummary(
        Long id,
        String title,
        String contentType,
        String s3Bucket,
        String s3Key,
        String eTag,
        long sizeBytes,
        Instant createdAt
) {
}
