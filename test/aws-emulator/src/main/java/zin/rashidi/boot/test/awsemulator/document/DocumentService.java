package zin.rashidi.boot.test.awsemulator.document;

import java.util.Optional;
import java.util.UUID;

import io.awspring.cloud.sqs.operations.SqsTemplate;
import org.springframework.stereotype.Service;
import zin.rashidi.boot.test.awsemulator.storage.ObjectStorage;

@Service
class DocumentService {

    private final ObjectStorage objectStorage;
    private final SqsTemplate sqsTemplate;
    private final DocumentQueueProperties queueProperties;

    DocumentService(
            ObjectStorage objectStorage,
            SqsTemplate sqsTemplate,
            DocumentQueueProperties queueProperties
    ) {
        this.objectStorage = objectStorage;
        this.sqsTemplate = sqsTemplate;
        this.queueProperties = queueProperties;
    }

    DocumentSummary submit(DocumentSubmission submission) {
        var id = UUID.randomUUID().toString();
        var key = storageKey(id);
        objectStorage.store(key, new DocumentContent(id, submission.title(), submission.content()));
        sqsTemplate.send(queueProperties.queue(), new DocumentUploadedEvent(id, key));
        return new DocumentSummary(id, submission.title(), key);
    }

    Optional<DocumentContent> find(String id) {
        return objectStorage.read(storageKey(id), DocumentContent.class);
    }

    boolean delete(String id) {
        return objectStorage.delete(storageKey(id));
    }

    private static String storageKey(String id) {
        return "documents/" + id + ".json";
    }

}
