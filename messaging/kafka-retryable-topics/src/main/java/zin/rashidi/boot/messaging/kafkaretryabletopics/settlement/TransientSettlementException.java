package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

class TransientSettlementException extends RuntimeException {

    TransientSettlementException(String message) {
        super(message);
    }

}
