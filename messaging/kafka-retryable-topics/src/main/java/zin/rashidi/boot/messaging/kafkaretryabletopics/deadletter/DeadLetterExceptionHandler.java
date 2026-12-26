package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class DeadLetterExceptionHandler {

    private static final URI NOT_FOUND_TYPE = URI.create("https://rashidi.zin.my/problems/dead-letter-not-found");
    private static final URI ALREADY_REPLAYED_TYPE = URI.create("https://rashidi.zin.my/problems/dead-letter-already-replayed");

    @ExceptionHandler(DeadLetterNotFoundException.class)
    ProblemDetail handleNotFound(DeadLetterNotFoundException ex) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setType(NOT_FOUND_TYPE);
        problem.setTitle("Dead Letter Entry Not Found");
        return problem;
    }

    @ExceptionHandler(DeadLetterAlreadyReplayedException.class)
    ProblemDetail handleAlreadyReplayed(DeadLetterAlreadyReplayedException ex) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setType(ALREADY_REPLAYED_TYPE);
        problem.setTitle("Dead Letter Entry Already Replayed");
        return problem;
    }

}
