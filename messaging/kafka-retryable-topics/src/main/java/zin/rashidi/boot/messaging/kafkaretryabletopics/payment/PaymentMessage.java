package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import java.math.BigDecimal;

public record PaymentMessage(
        Long paymentId,
        String reference,
        BigDecimal amount,
        String currency
) {
}
