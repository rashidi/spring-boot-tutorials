package zin.rashidi.boot.test.awsemulator.archive;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/archives")
class ArchiveResource {

    private final ArchiveService archiveService;

    ArchiveResource(ArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    @GetMapping("/{id}")
    ResponseEntity<ArchivedDocument> find(@PathVariable String id) {
        return archiveService.find(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

}
