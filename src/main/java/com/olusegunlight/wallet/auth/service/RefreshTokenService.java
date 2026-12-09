package com.olusegunlight.wallet.auth.service;

import com.olusegunlight.wallet.auth.config.JwtProperties;
import com.olusegunlight.wallet.auth.entity.RefreshToken;
import com.olusegunlight.wallet.auth.repository.RefreshTokenRepository;
import com.olusegunlight.wallet.user.entity.UserAccount;
import com.olusegunlight.wallet.user.repository.UserAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class RefreshTokenService {
    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository tokens;
    private final UserAccountRepository users;
    private final JwtProperties properties;

    public RefreshTokenService(RefreshTokenRepository tokens, UserAccountRepository users, JwtProperties properties) {
        this.tokens = tokens;
        this.users = users;
        this.properties = properties;
    }

    @Transactional
    public String issue(String email) {
        UserAccount user = users.findByEmail(email).orElseThrow();
        return create(user, UUID.randomUUID(), Instant.now());
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public Rotation rotate(String rawToken) {
        Instant now = Instant.now();
        RefreshToken current = tokens.findByTokenHash(hash(rawToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        if (current.isRevoked()) {
            int revoked = tokens.revokeFamily(current.getFamilyId(), now);
            log.warn("Refresh token reuse detected; revoked {} token(s) in family {}", revoked, current.getFamilyId());
            throw new InvalidRefreshTokenException();
        }
        if (current.isExpiredAt(now)) {
            throw new InvalidRefreshTokenException();
        }

        current.revoke(now);
        UserAccount user = current.getUser();
        return new Rotation(user.getEmail(), create(user, current.getFamilyId(), now));
    }

    @Transactional
    public void revoke(String rawToken) {
        tokens.findByTokenHash(hash(rawToken))
                .ifPresent(token -> tokens.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    private String create(UserAccount user, UUID familyId, Instant now) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(user, familyId, hash(rawToken), now, now.plus(properties.refreshTokenTtl())));
        return rawToken;
    }

    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    public record Rotation(String email, String refreshToken) {
    }
}
