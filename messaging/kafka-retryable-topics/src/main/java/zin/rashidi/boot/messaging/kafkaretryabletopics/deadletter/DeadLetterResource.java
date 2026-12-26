package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dead-letters")
class DeadLetterResource {

    private final DeadLetterOperations deadLetterOperations;

    DeadLetterResource(DeadLetterOperations deadLetterOperations) {
        this.deadLetterOperations = deadLetterOperations;
    }

    @GetMapping
    List<DeadLetterSummary> findAll() {
        return deadLetterOperations.findAll();
    }

    @PostMapping("/{id}/replay")
    ResponseEntity<DeadLetterSummary> replay(@PathVariable Long id) {
        return ResponseEntity.accepted().body(deadLetterOperations.replay(id));
    }

}
