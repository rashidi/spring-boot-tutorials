package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.math.BigDecimal;

public record TransferResult(
        String sourceAccountNumber,
        String targetAccountNumber,
        BigDecimal amount,
        BigDecimal remainingBalance,
        String verifiedSubject,
        String verifiedActor
) {
}
