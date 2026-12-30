package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

@Service
class LedgerService {

    private final LedgerAccountRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    LedgerService(LedgerAccountRepository repository, ApplicationEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    @PreAuthorize("hasAuthority('SCOPE_accounts:read') and @ledgerAccess.matchesTenant(#accountNumber, principal)")
    AccountSnapshot getAccount(String accountNumber, Jwt jwt) {
        var account = repository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));

        return new AccountSnapshot(
                account.accountNumber(),
                account.tenantId(),
                account.owner(),
                account.balance(),
                jwt.getSubject(),
                extractActor(jwt),
                extractScopes(jwt)
        );
    }

    @Transactional
    @PreAuthorize("hasAuthority('SCOPE_accounts:write') and @ledgerAccess.matchesTenant(#sourceAccountNumber, principal) and @ledgerAccess.matchesTenant(#targetAccountNumber, principal)")
    TransferResult transfer(
            String sourceAccountNumber,
            String targetAccountNumber,
            BigDecimal amount,
            Jwt jwt,
            String correlationId
    ) {
        if (sourceAccountNumber.equals(targetAccountNumber)) {
            throw new SameAccountTransferException(sourceAccountNumber);
        }

        var source = repository.findByAccountNumber(sourceAccountNumber)
                .orElseThrow(() -> new AccountNotFoundException(sourceAccountNumber));
        var target = repository.findByAccountNumber(targetAccountNumber)
                .orElseThrow(() -> new AccountNotFoundException(targetAccountNumber));

        if (source.balance().compareTo(amount) < 0) {
            throw new InsufficientFundsException(sourceAccountNumber);
        }

        var updatedSource = repository.save(source.debit(amount));
        repository.save(target.credit(amount));

        var actor = extractActor(jwt);
        eventPublisher.publishEvent(new TransferRecordedEvent(
                sourceAccountNumber,
                targetAccountNumber,
                amount,
                source.tenantId(),
                jwt.getSubject(),
                actor,
                correlationId,
                Instant.now()
        ));

        return new TransferResult(
                sourceAccountNumber,
                targetAccountNumber,
                amount,
                updatedSource.balance(),
                jwt.getSubject(),
                actor
        );
    }

    private String extractActor(Jwt jwt) {
        Map<String, Object> actorClaim = jwt.getClaim(ZeroTrustClaims.CLAIM_ACTOR);
        return (String) actorClaim.get(ZeroTrustClaims.CLAIM_ACTOR_SUBJECT);
    }

    private Set<String> extractScopes(Jwt jwt) {
        var scopeClaim = jwt.getClaimAsString(ZeroTrustClaims.CLAIM_SCOPE);
        return Arrays.stream(scopeClaim.split("\\s+"))
                .collect(Collectors.toUnmodifiableSet());
    }

}
