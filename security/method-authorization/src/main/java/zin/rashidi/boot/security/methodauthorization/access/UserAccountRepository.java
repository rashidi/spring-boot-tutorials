package zin.rashidi.boot.security.methodauthorization.access;

import org.springframework.data.repository.CrudRepository;

import java.util.Optional;

interface UserAccountRepository extends CrudRepository<UserAccount, Long> {

    Optional<UserAccount> findByUsername(String username);

}
