package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = LedgerResource.class)
class LedgerExceptionHandler {

    @ExceptionHandler(AccountNotFoundException.class)
    ProblemDetail handleNotFound(AccountNotFoundException ex) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Account Not Found");
        problem.setType(URI.create("https://rashidi.zin.my/problems/account-not-found"));
        return problem;
    }

    @ExceptionHandler(InsufficientFundsException.class)
    ProblemDetail handleInsufficientFunds(InsufficientFundsException ex) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Insufficient Funds");
        problem.setType(URI.create("https://rashidi.zin.my/problems/insufficient-funds"));
        return problem;
    }

    @ExceptionHandler(SameAccountTransferException.class)
    ProblemDetail handleSameAccount(SameAccountTransferException ex) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Invalid Transfer");
        problem.setType(URI.create("https://rashidi.zin.my/problems/invalid-transfer"));
        return problem;
    }

}
