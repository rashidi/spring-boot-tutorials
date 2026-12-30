package zin.rashidi.boot.security.zerotrustjwt.ledger;

import org.springframework.security.oauth2.jwt.Jwt;

public interface LedgerAccess {

    boolean matchesTenant(String accountNumber, Jwt jwt);

}
