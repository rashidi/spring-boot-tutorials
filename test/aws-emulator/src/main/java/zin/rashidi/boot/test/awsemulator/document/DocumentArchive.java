package zin.rashidi.boot.test.awsemulator.document;

import java.util.List;

public interface DocumentArchive {

    DocumentSummary archive(CreateDocumentRequest request);

    List<DocumentSummary> listAll();

    DocumentSummary findById(Long id);

    DocumentContent downloadContent(Long id);

    void delete(Long id);

}
