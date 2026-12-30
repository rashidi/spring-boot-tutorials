package zin.rashidi.boot.security.zerotrustjwt.ledger;

import java.util.Optional;

import org.springframework.data.repository.ListCrudRepository;

interface LedgerAccountRepository extends ListCrudRepository<LedgerAccount, Long> {

    Optional<LedgerAccount> findByAccountNumber(String accountNumber);

}
