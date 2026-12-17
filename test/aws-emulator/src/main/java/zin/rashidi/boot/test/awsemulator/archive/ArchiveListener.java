package zin.rashidi.boot.test.awsemulator.archive;

import io.awspring.cloud.sqs.annotation.SqsListener;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.test.awsemulator.document.DocumentUploadedEvent;

@Component
class ArchiveListener {

    private final ArchiveService archiveService;

    ArchiveListener(ArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    @SqsListener("${app.aws.sqs.queue}")
    void onDocumentUploaded(DocumentUploadedEvent event) {
        archiveService.archive(event);
    }

}
