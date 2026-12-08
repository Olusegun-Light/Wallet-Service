package com.olusegunlight.wallet.user.service;

import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    private static final String EMAIL_UNIQUE_INDEX = "users_email_key";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserAccountRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserAccount register(RegisterRequest request) {
        String email = normalise(request.email());
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        UserAccount user = new UserAccount(email, passwordEncoder.encode(request.password()),
                request.fullName().strip(), Role.CUSTOMER);
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cve
                    && EMAIL_UNIQUE_INDEX.equals(cve.getConstraintName())) {
                throw new EmailAlreadyRegisteredException(email);
            }
            throw ex;
        }
    }

    static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}

