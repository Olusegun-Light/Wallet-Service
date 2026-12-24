package com.olusegunlight.wallet.user.service;

import com.olusegunlight.wallet.audit.annotation.Audited;
import com.olusegunlight.wallet.common.security.Requester;
import com.olusegunlight.wallet.outbox.service.OutboxService;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.dto.UpdateProfileRequest;
import com.olusegunlight.wallet.user.entity.Role;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class UserService {

    private static final String EMAIL_UNIQUE_INDEX = "users_email_key";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final OutboxService outbox;

    public UserService(UserAccountRepository users, PasswordEncoder passwordEncoder, OutboxService outbox) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.outbox = outbox;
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
            UserAccount saved = users.saveAndFlush(user);
            outbox.enqueue(OpenWalletHandler.TYPE, saved.getId());
            return saved;
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException cve
                    && EMAIL_UNIQUE_INDEX.equals(cve.getConstraintName())) {
                throw new EmailAlreadyRegisteredException(email);
            }
            throw ex;
        }
    }

    @Transactional
    public UserAccount signInWithGoogle(String subject, String email, String fullName) {
        Optional<UserAccount> linked = users.findByGoogleSubject(subject);
        if (linked.isPresent()) {
            return requireCustomer(linked.get());
        }
        Optional<UserAccount> sameEmail = users.findByEmail(normalise(email));
        if (sameEmail.isPresent()) {
            UserAccount user = requireCustomer(sameEmail.get());
            if (user.getGoogleSubject() != null) {
                throw new GoogleSignInException("google_account_mismatch");
            }
            user.linkGoogle(subject);
            return user;
        }
        String unusablePassword = passwordEncoder.encode(UUID.randomUUID().toString());
        UserAccount user = new UserAccount(normalise(email), unusablePassword, fullName, Role.CUSTOMER);
        user.linkGoogle(subject);
        UserAccount saved = users.saveAndFlush(user);
        outbox.enqueue(OpenWalletHandler.TYPE, saved.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public UserAccount findById(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
    }

    @Transactional(readOnly = true)
    public UserAccount findByEmail(String email) {
        return users.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("No user with that email"));
    }

    @Transactional
    public UserAccount attachLedgerAccount(UUID userId, String ledgerAccountId) {
        UserAccount user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        user.attachLedgerAccount(ledgerAccountId);
        return user;
    }

    @Transactional(readOnly = true)
    public UserAccount findVisibleTo(UUID userId, Requester requester) {
        Optional<UserAccount> user = requester.staff()
                ? users.findById(userId)
                : users.findByIdAndEmail(userId, requester.email());
        return user.orElseThrow(() -> new UserNotFoundException(userId));
    }

    @Transactional
    public UserAccount updateOwnProfile(UUID userId, String requesterEmail, UpdateProfileRequest request) {
        UserAccount user = users.findByIdAndEmail(userId, requesterEmail)
                .orElseThrow(() -> new UserNotFoundException(userId));
        user.rename(request.fullName().strip());
        return user;
    }

    @Audited(action = "ROLE_CHANGE")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserAccount changeRole(UUID userId, Role newRole, String actorEmail) {
        UserAccount user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        if (user.getEmail().equals(actorEmail)) {
            throw new CannotChangeOwnRoleException();
        }
        user.changeRole(newRole);
        return user;
    }

    private static UserAccount requireCustomer(UserAccount user) {
        if (user.getRole() != Role.CUSTOMER) {
            throw new GoogleSignInException("staff_must_use_password");
        }
        return user;
    }

    static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
