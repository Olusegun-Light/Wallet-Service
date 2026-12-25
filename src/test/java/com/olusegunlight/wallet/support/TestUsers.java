package com.olusegunlight.wallet.support;

import com.olusegunlight.wallet.auth.service.AuthService;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import com.olusegunlight.wallet.user.service.RegistrationService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;
import java.util.UUID;

public class TestUsers {

    public static final String PASSWORD = "correct-horse-battery";

    private final RegistrationService registrationService;
    private final AuthService authService;
    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public TestUsers(RegistrationService registrationService, AuthService authService, UserAccountRepository users,
                     PasswordEncoder passwordEncoder) {
        this.registrationService = registrationService;
        this.authService = authService;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public String newCustomer() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        registrationService.register(new RegisterRequest(email, PASSWORD, "Ada Obi"));
        return email;
    }

    public String tokenFor(String email) {
        return authService.login(email, PASSWORD).accessToken();
    }

    public String newCustomerToken() {
        return tokenFor(newCustomer());
    }

    public String newStaff(Role role) {
        String email = role.name().toLowerCase(Locale.ROOT) + "-" + UUID.randomUUID() + "@example.com";
        users.save(new UserAccount(email, passwordEncoder.encode(PASSWORD), "Staff Member", role));
        return email;
    }

    public String newStaffToken(Role role) {
        return tokenFor(newStaff(role));
    }
}
