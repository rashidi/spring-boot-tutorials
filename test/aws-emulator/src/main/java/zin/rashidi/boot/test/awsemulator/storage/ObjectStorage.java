package zin.rashidi.boot.test.awsemulator.storage;

import java.util.Optional;

public interface ObjectStorage {

    void store(String key, Object payload);

    <T> Optional<T> read(String key, Class<T> type);

    boolean delete(String key);

}
