package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.math.BigDecimal;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("ledger_accounts")
record LedgerAccount(
        @Id Long id,
        String accountNumber,
        String tenantId,
        String owner,
        BigDecimal balance
) {

    LedgerAccount debit(BigDecimal amount) {
        return new LedgerAccount(id, accountNumber, tenantId, owner, balance.subtract(amount));
    }

    LedgerAccount credit(BigDecimal amount) {
        return new LedgerAccount(id, accountNumber, tenantId, owner, balance.add(amount));
    }

}
