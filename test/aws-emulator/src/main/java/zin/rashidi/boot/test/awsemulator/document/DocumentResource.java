package zin.rashidi.boot.test.awsemulator.document;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
class DocumentResource {

    private final DocumentArchive documentArchive;

    DocumentResource(DocumentArchive documentArchive) {
        this.documentArchive = documentArchive;
    }

    @PostMapping
    ResponseEntity<DocumentSummary> create(@Valid @RequestBody CreateDocumentRequest request) {
        var created = documentArchive.archive(request);
        return ResponseEntity.created(URI.create("/api/documents/" + created.id())).body(created);
    }

    @GetMapping
    List<DocumentSummary> listAll() {
        return documentArchive.listAll();
    }

    @GetMapping("/{id}")
    DocumentSummary findById(@PathVariable Long id) {
        return documentArchive.findById(id);
    }

    @GetMapping("/{id}/content")
    ResponseEntity<byte[]> downloadContent(@PathVariable Long id) {
        var content = documentArchive.downloadContent(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.contentType()))
                .body(content.bytes());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable Long id) {
        documentArchive.delete(id);
        return ResponseEntity.noContent().build();
    }

}
