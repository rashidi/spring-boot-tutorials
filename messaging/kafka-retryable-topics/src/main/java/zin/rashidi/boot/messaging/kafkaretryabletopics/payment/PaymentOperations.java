package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

public interface PaymentOperations {

    PaymentRecord submit(PaymentRequest request);

    PaymentRecord findById(Long id);

    void recordAttempt(Long paymentId);

    void markSettled(Long paymentId);

    void markDeadLettered(Long paymentId, String failureReason);

    void republishForReplay(Long paymentId);

}
