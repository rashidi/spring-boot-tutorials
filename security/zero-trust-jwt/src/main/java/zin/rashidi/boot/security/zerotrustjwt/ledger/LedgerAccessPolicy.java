package zin.rashidi.boot.security.zerotrustjwt.ledger;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

@Component("ledgerAccess")
class LedgerAccessPolicy implements LedgerAccess {

    private final LedgerAccountRepository repository;

    LedgerAccessPolicy(LedgerAccountRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean matchesTenant(String accountNumber, Jwt jwt) {
        var jwtTenant = jwt.getClaimAsString(ZeroTrustClaims.CLAIM_TENANT);
        return repository.findByAccountNumber(accountNumber)
                .map(account -> account.tenantId().equals(jwtTenant))
                .orElse(true);
    }

}
