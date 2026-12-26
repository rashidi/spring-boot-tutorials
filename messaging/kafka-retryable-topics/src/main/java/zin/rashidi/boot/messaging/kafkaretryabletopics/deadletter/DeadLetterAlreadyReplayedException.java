package zin.rashidi.boot.messaging.kafkaretryabletopics.deadletter;

class DeadLetterAlreadyReplayedException extends RuntimeException {

    DeadLetterAlreadyReplayedException(Long id) {
        super("Dead letter entry has already been replayed: " + id);
    }

}
