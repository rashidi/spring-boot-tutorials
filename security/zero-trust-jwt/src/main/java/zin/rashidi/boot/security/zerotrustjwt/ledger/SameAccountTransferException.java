package zin.rashidi.boot.security.zerotrustjwt.ledger;

class SameAccountTransferException extends RuntimeException {

    SameAccountTransferException(String accountNumber) {
        super("Source and target account '%s' must be different".formatted(accountNumber));
    }

}
