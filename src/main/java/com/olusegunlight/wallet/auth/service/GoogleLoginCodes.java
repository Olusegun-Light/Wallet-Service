package com.olusegunlight.wallet.auth.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

@Component
public class GoogleLoginCodes {

    private static final Duration LIFETIME = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;

    public GoogleLoginCodes(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public String issue(String email) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set(keyFor(code), email, LIFETIME);
        return code;
    }

    public String redeem(String code) {
        String email = redis.opsForValue().getAndDelete(keyFor(code));
        if (email == null) {
            throw new InvalidLoginCodeException();
        }
        return email;
    }

    private static String keyFor(String code) {
        return "google-login:" + code;
    }
}
