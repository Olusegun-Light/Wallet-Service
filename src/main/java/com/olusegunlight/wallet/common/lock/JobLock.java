package com.olusegunlight.wallet.common.lock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Component
public class JobLock {

    private static final Logger log = LoggerFactory.getLogger(JobLock.class);

    private static final RedisScript<Long> RELEASE_IF_OWNER = RedisScript.of("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;

    public JobLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean runExclusively(String jobName, Duration maxRunTime, Runnable job) {
        String key = "lock:" + jobName;
        String token = UUID.randomUUID().toString();
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(key, token, maxRunTime);
        } catch (DataAccessException ex) {
            log.warn("Job lock unavailable, running {} without it: {}", jobName, ex.getMessage());
            job.run();
            return true;
        }
        if (!Boolean.TRUE.equals(acquired)) {
            log.debug("Skipping {}: another instance holds the lock", jobName);
            return false;
        }
        try {
            job.run();
            return true;
        } finally {
            release(key, token);
        }
    }

    private void release(String key, String token) {
        try {
            redis.execute(RELEASE_IF_OWNER, List.of(key), token);
        } catch (DataAccessException ex) {
            log.warn("Could not release {}; it will expire on its own: {}", key, ex.getMessage());
        }
    }
}
