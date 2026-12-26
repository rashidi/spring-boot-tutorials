package zin.rashidi.boot.messaging.kafkaretryabletopics.payment;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record PaymentRequest(
        @NotBlank String reference,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String currency
) {
}
