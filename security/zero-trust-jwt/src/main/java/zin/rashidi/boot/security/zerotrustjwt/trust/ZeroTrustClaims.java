package zin.rashidi.boot.security.zerotrustjwt.trust;

import java.util.List;

public interface ZeroTrustClaims {

    String AUDIENCE_GATEWAY = "edge-gateway";
    String AUDIENCE_LEDGER = "ledger-service";
    String AUDIENCE_AUDIT = "audit-service";

    String CLAIM_TENANT = "tenant";
    String CLAIM_SCOPE = "scope";
    String CLAIM_ACTOR = "act";
    String CLAIM_ACTOR_SUBJECT = "sub";

    String SCOPE_ACCOUNTS_READ = "accounts:read";
    String SCOPE_ACCOUNTS_WRITE = "accounts:write";
    String SCOPE_AUDIT_READ = "audit:read";

    String HEADER_CORRELATION_ID = "X-Correlation-Id";
    String HEADER_GATEWAY_ROUTE = "X-Gateway-Route";

    List<String> UNTRUSTED_IDENTITY_HEADERS = List.of(
            "X-User-Id",
            "X-User-Roles",
            "X-Tenant-Id",
            "X-Actor-Id",
            "X-Forwarded-User"
    );

}
