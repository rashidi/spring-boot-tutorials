package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

import java.util.List;

public interface DeadLetterOperations {

    List<DeadLetterSummary> findAll();

    DeadLetterSummary replay(Long id);

}
