package zin.rashidi.boot.messaging.kafkaretryabletopics.settlement;

class PermanentPaymentException extends RuntimeException {

    PermanentPaymentException(String message) {
        super(message);
    }

}
