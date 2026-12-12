package zin.rashidi.boot.security.methodauthorization.access;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
class DatabaseUserDetailsService implements UserDetailsService {

    private final UserAccountRepository repository;

    DatabaseUserDetailsService(UserAccountRepository repository) {
        this.repository = repository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        var account = repository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User account not found: " + username));

        return User.withUsername(account.username())
                .password(account.password())
                .roles(account.role())
                .disabled(!account.enabled())
                .build();
    }

}
