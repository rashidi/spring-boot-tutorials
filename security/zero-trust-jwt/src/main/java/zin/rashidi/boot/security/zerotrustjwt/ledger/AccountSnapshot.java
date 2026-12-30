package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.math.BigDecimal;
import java.util.Set;

public record AccountSnapshot(
        String accountNumber,
        String tenantId,
        String owner,
        BigDecimal balance,
        String verifiedSubject,
        String verifiedActor,
        Set<String> verifiedScopes
) {
}
