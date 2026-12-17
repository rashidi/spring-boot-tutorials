package zin.rashidi.boot.test.awsemulator.storage;

public interface ObjectStorage {

    StoredObject upload(String key, String contentType, byte[] content);

    byte[] download(String key);

    void delete(String key);

}
