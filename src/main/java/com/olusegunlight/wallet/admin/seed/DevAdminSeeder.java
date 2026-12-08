package com.olusegunlight.wallet.admin.seed;

import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevAdminSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DevAdminSeeder.class);
    static final String EMAIL = "ops@wallet.local";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public DevAdminSeeder(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(EMAIL)) {
            return;
        }
        users.save(new UserAccount(EMAIL, passwordEncoder.encode("ops-password-dev"), "Dev Ops", Role.ADMIN));
        log.info("Seeded dev admin {}", EMAIL);
    }
}
