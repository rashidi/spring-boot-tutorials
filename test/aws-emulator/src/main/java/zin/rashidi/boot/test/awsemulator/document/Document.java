package zin.rashidi.boot.test.awsemulator.document;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("documents")
record Document(
        @Id Long id,
        String title,
        String contentType,
        @Column("s3_bucket") String s3Bucket,
        @Column("s3_key") String s3Key,
        String etag,
        long sizeBytes,
        Instant createdAt
) {

    DocumentSummary toSummary() {
        return new DocumentSummary(
                id,
                title,
                contentType,
                s3Bucket,
                s3Key,
                etag,
                sizeBytes,
                createdAt
        );
    }

}
