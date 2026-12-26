package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

public enum PaymentStatus {
    PENDING,
    SETTLED,
    DEAD_LETTERED
}
