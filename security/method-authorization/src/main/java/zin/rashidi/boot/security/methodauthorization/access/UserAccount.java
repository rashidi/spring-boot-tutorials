package zin.rashidi.boot.security.methodauthorization.access;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("user_accounts")
record UserAccount(
        @Id Long id,
        String username,
        String password,
        String role,
        boolean enabled
) {
}
