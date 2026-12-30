package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferRequest(
        @NotBlank String targetAccountNumber,
        @NotNull @Positive BigDecimal amount
) {
}
