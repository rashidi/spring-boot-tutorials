package zin.rashidi.boot.security.zerotrustjwt.ledger;

class AccountNotFoundException extends RuntimeException {

    AccountNotFoundException(String accountNumber) {
        super("Ledger account '%s' was not found".formatted(accountNumber));
    }

}
