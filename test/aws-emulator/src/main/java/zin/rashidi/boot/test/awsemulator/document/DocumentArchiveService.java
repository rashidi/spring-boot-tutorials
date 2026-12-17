package zin.rashidi.boot.test.awsemulator.document;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zin.rashidi.boot.test.awsemulator.storage.ObjectStorage;

@Service
class DocumentArchiveService implements DocumentArchive {

    private final DocumentRepository repository;
    private final ObjectStorage objectStorage;

    DocumentArchiveService(DocumentRepository repository, ObjectStorage objectStorage) {
        this.repository = repository;
        this.objectStorage = objectStorage;
    }

    @Override
    @Transactional
    public DocumentSummary archive(CreateDocumentRequest request) {
        var bytes = request.content().getBytes(StandardCharsets.UTF_8);
        var key = "documents/" + UUID.randomUUID() + "-" + slugify(request.title());
        var stored = objectStorage.upload(key, request.contentType(), bytes);

        var saved = repository.save(new Document(
                null,
                request.title(),
                request.contentType(),
                stored.bucket(),
                stored.key(),
                stored.eTag(),
                stored.sizeBytes(),
                Instant.now().truncatedTo(ChronoUnit.MICROS)
        ));

        return saved.toSummary();
    }

    @Override
    public List<DocumentSummary> listAll() {
        return repository.findAllByOrderByIdAsc()
                .stream()
                .map(Document::toSummary)
                .toList();
    }

    @Override
    public DocumentSummary findById(Long id) {
        return loadDocument(id).toSummary();
    }

    @Override
    public DocumentContent downloadContent(Long id) {
        var document = loadDocument(id);
        var bytes = objectStorage.download(document.s3Key());

        return new DocumentContent(document.contentType(), bytes);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        var document = loadDocument(id);
        objectStorage.delete(document.s3Key());
        repository.deleteById(document.id());
    }

    private Document loadDocument(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    private static String slugify(String title) {
        return title.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
    }

}
