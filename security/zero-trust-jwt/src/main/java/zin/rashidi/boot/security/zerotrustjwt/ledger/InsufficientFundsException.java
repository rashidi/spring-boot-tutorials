package zin.rashidi.boot.security.zerotrustjwt.ledger;

class InsufficientFundsException extends RuntimeException {

    InsufficientFundsException(String accountNumber) {
        super("Ledger account '%s' has insufficient balance".formatted(accountNumber));
    }

}
