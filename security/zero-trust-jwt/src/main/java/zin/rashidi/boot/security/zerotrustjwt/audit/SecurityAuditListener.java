package zin.rashidi.boot.security.zerotrustjwt.audit;

import java.time.Instant;
import java.util.Map;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.context.event.EventListener;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import zin.rashidi.boot.security.zerotrustjwt.gateway.TokenExchangedEvent;
import zin.rashidi.boot.security.zerotrustjwt.ledger.TransferRecordedEvent;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

@Component
class SecurityAuditListener {

    private final AuditEventRepository repository;

    SecurityAuditListener(AuditEventRepository repository) {
        this.repository = repository;
    }

    @EventListener
    void onTokenExchanged(TokenExchangedEvent event) {
        var scopes = String.join(",", event.grantedScopes().stream().sorted().toList());
        repository.save(new AuditEvent(
                null,
                "TOKEN_EXCHANGED",
                event.subject(),
                event.actor(),
                event.tenant(),
                event.targetAudience(),
                event.correlationId(),
                "Delegated internal JWT minted with scopes [%s]".formatted(scopes),
                event.occurredAt()
        ));
    }

    @EventListener
    void onTransferRecorded(TransferRecordedEvent event) {
        var detail = "Transferred %s from %s to %s".formatted(
                event.amount(),
                event.sourceAccountNumber(),
                event.targetAccountNumber()
        );
        repository.save(new AuditEvent(
                null,
                "TRANSFER_AUTHORIZED",
                event.subject(),
                event.actor(),
                event.tenantId(),
                ZeroTrustClaims.AUDIENCE_LEDGER,
                event.correlationId(),
                detail,
                event.occurredAt()
        ));
    }

    @EventListener
    void onAuthorizationDenied(AuthorizationDeniedEvent<?> event) {
        if (!(event.getSource() instanceof MethodInvocation invocation)) {
            return;
        }
        var jwt = ((JwtAuthenticationToken) event.getAuthentication().get()).getToken();
        Map<String, Object> actorClaim = jwt.getClaim(ZeroTrustClaims.CLAIM_ACTOR);
        var actor = (String) actorClaim.get(ZeroTrustClaims.CLAIM_ACTOR_SUBJECT);
        var target = invocation.getMethod().getDeclaringClass().getSimpleName()
                + "#" + invocation.getMethod().getName();
        repository.save(new AuditEvent(
                null,
                "AUTHORIZATION_DENIED",
                jwt.getSubject(),
                actor,
                jwt.getClaimAsString(ZeroTrustClaims.CLAIM_TENANT),
                target,
                "n/a",
                "Method authorization denied for " + target,
                Instant.now()
        ));
    }

}
