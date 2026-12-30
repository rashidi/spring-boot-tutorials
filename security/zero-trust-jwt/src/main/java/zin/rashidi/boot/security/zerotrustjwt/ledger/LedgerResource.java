package zin.rashidi.boot.security.zerotrustjwt.ledger;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import zin.rashidi.boot.security.zerotrustjwt.trust.ZeroTrustClaims;

@RestController
@RequestMapping("/internal/ledger/accounts")
class LedgerResource {

    private final LedgerService ledgerService;

    LedgerResource(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/{accountNumber}")
    AccountSnapshot getAccount(
            @PathVariable String accountNumber,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ledgerService.getAccount(accountNumber, jwt);
    }

    @PostMapping("/{accountNumber}/transfers")
    TransferResult transfer(
            @PathVariable String accountNumber,
            @Valid @RequestBody TransferRequest request,
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = ZeroTrustClaims.HEADER_CORRELATION_ID, defaultValue = "direct") String correlationId
    ) {
        return ledgerService.transfer(
                accountNumber,
                request.targetAccountNumber(),
                request.amount(),
                jwt,
                correlationId
        );
    }

}
