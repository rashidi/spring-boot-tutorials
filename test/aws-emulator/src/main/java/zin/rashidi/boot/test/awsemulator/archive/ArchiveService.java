package zin.rashidi.boot.test.awsemulator.archive;

import java.util.Optional;

import org.springframework.stereotype.Service;
import zin.rashidi.boot.test.awsemulator.document.DocumentContent;
import zin.rashidi.boot.test.awsemulator.document.DocumentUploadedEvent;
import zin.rashidi.boot.test.awsemulator.storage.ObjectStorage;

@Service
class ArchiveService {

    private final ObjectStorage objectStorage;

    ArchiveService(ObjectStorage objectStorage) {
        this.objectStorage = objectStorage;
    }

    void archive(DocumentUploadedEvent event) {
        objectStorage.read(event.storageKey(), DocumentContent.class)
                .ifPresent(document -> {
                    var content = document.content();
                    int wordCount = (content == null || content.isBlank()) ? 0 : content.trim().split("\\s+").length;
                    var archived = new ArchivedDocument(document.id(), document.title(), wordCount);
                    objectStorage.store(archiveKey(document.id()), archived);
                });
    }

    Optional<ArchivedDocument> find(String documentId) {
        return objectStorage.read(archiveKey(documentId), ArchivedDocument.class);
    }

    private static String archiveKey(String documentId) {
        return "archives/" + documentId + ".json";
    }

}
