package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

class PaymentNotFoundException extends RuntimeException {

    PaymentNotFoundException(Long paymentId) {
        super("Payment not found: " + paymentId);
    }

}
