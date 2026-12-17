package zin.rashidi.boot.test.awsemulator.document;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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

    private final DocumentService documentService;

    DocumentResource(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping
    ResponseEntity<DocumentSummary> submit(@Valid @RequestBody DocumentSubmission submission) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(documentService.submit(submission));
    }

    @GetMapping("/{id}")
    ResponseEntity<DocumentContent> find(@PathVariable String id) {
        return documentService.find(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable String id) {
        return documentService.delete(id)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }

}
