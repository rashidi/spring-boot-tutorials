package zin.rashidi.boot.test.awsemulator.storage;

import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
class S3ObjectStorage implements ObjectStorage {

    private final S3Client s3Client;
    private final StorageProperties properties;

    S3ObjectStorage(S3Client s3Client, StorageProperties properties) {
        this.s3Client = s3Client;
        this.properties = properties;
    }

    @Override
    public StoredObject upload(String key, String contentType, byte[] content) {
        var bucket = properties.bucket();
        var request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType(contentType)
                .build();

        var response = s3Client.putObject(request, RequestBody.fromBytes(content));

        return new StoredObject(bucket, key, response.eTag(), content.length);
    }

    @Override
    public byte[] download(String key) {
        var request = GetObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build();

        return s3Client.getObjectAsBytes(request).asByteArray();
    }

    @Override
    public void delete(String key) {
        var request = DeleteObjectRequest.builder()
                .bucket(properties.bucket())
                .key(key)
                .build();

        s3Client.deleteObject(request);
    }

}
