package zin.rashidi.boot.test.awsemulator.storage;

import java.util.Optional;

import io.awspring.cloud.s3.S3Template;
import org.springframework.stereotype.Service;

@Service
class S3ObjectStorage implements ObjectStorage {

    private final S3Template s3Template;
    private final StorageProperties properties;

    S3ObjectStorage(S3Template s3Template, StorageProperties properties) {
        this.s3Template = s3Template;
        this.properties = properties;
    }

    @Override
    public void store(String key, Object payload) {
        s3Template.store(properties.bucket(), key, payload);
    }

    @Override
    public <T> Optional<T> read(String key, Class<T> type) {
        if (!s3Template.objectExists(properties.bucket(), key)) {
            return Optional.empty();
        }
        return Optional.ofNullable(s3Template.read(properties.bucket(), key, type));
    }

    @Override
    public boolean delete(String key) {
        if (!s3Template.objectExists(properties.bucket(), key)) {
            return false;
        }
        s3Template.deleteObject(properties.bucket(), key);
        return true;
    }

}
