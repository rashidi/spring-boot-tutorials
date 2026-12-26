package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

class DeadLetterNotFoundException extends RuntimeException {

    DeadLetterNotFoundException(Long id) {
        super("Dead letter entry not found: " + id);
    }

}
