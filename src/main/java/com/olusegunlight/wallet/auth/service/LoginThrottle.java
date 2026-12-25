package com.olusegunlight.wallet.auth.service;

import com.olusegunlight.wallet.auth.config.LoginThrottleProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Component
public class LoginThrottle {

    private static final Logger log = LoggerFactory.getLogger(LoginThrottle.class);

    private static final RedisScript<Long> INCREMENT_WITH_EXPIRY = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """, Long.class);

    private final StringRedisTemplate redis;
    private final LoginThrottleProperties properties;

    public LoginThrottle(StringRedisTemplate redis, LoginThrottleProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public void checkAllowed(String email) {
        String key = keyFor(email);
        String failures;
        try {
            failures = redis.opsForValue().get(key);
        } catch (DataAccessException ex) {
            log.warn("Login throttle unavailable, allowing the attempt: {}", ex.getMessage());
            return;
        }
        if (failures != null && Long.parseLong(failures) >= properties.maxFailures()) {
            throw new TooManyLoginAttemptsException(secondsLeft(key));
        }
    }

    public void recordFailure(String email) {
        try {
            redis.execute(INCREMENT_WITH_EXPIRY, List.of(keyFor(email)),
                    String.valueOf(properties.window().toMillis()));
        } catch (DataAccessException ex) {
            log.warn("Could not record a failed login: {}", ex.getMessage());
        }
    }

    public void reset(String email) {
        try {
            redis.delete(keyFor(email));
        } catch (DataAccessException ex) {
            log.warn("Could not reset failed logins: {}", ex.getMessage());
        }
    }

    private long secondsLeft(String key) {
        try {
            Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
            return ttl != null && ttl > 0 ? ttl : properties.window().toSeconds();
        } catch (DataAccessException ex) {
            return properties.window().toSeconds();
        }
    }

    private static String keyFor(String email) {
        return "login-failures:" + email.strip().toLowerCase(Locale.ROOT);
    }
}
