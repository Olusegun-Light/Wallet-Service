package com.olusegunlight.wallet.common.lock;

import com.olusegunlight.wallet.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JobLockTest {

    @Autowired
    JobLock jobLock;

    @Autowired
    StringRedisTemplate redis;

    @Test
    void whenTwoInstancesStartTogetherOnlyOneDoesTheWork() throws Exception {
        String job = uniqueJob();
        AtomicInteger runs = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        Runnable slowJob = () -> {
            runs.incrementAndGet();
            sleep(Duration.ofMillis(300));
        };

        try (ExecutorService instances = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> results = List.of(
                    instances.submit(() -> {
                        start.await();
                        return jobLock.runExclusively(job, Duration.ofMinutes(1), slowJob);
                    }),
                    instances.submit(() -> {
                        start.await();
                        return jobLock.runExclusively(job, Duration.ofMinutes(1), slowJob);
                    }));
            start.countDown();

            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(true, false);
        }
        assertThat(runs).hasValue(1);
    }

    @Test
    void theLockIsReleasedWhenTheJobFinishes() {
        String job = uniqueJob();
        AtomicInteger runs = new AtomicInteger();

        jobLock.runExclusively(job, Duration.ofMinutes(1), runs::incrementAndGet);
        jobLock.runExclusively(job, Duration.ofMinutes(1), runs::incrementAndGet);

        assertThat(runs).hasValue(2);
        assertThat(redis.hasKey("lock:" + job)).isFalse();
    }

    @Test
    void theLockIsReleasedEvenWhenTheJobFails() {
        String job = uniqueJob();

        assertThatThrownBy(() -> jobLock.runExclusively(job, Duration.ofMinutes(1), () -> {
            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(redis.hasKey("lock:" + job)).isFalse();
    }

    @Test
    void aJobThatOverstaysItsLockDoesNotDeleteTheNextOwnersLock() {
        String job = uniqueJob();

        jobLock.runExclusively(job, Duration.ofMinutes(1),
                () -> redis.opsForValue().set("lock:" + job, "another-instance"));

        assertThat(redis.opsForValue().get("lock:" + job)).isEqualTo("another-instance");
    }

    @Test
    void aLockLeftByACrashedInstanceExpiresOnItsOwn() {
        String job = uniqueJob();
        redis.opsForValue().set("lock:" + job, "crashed-instance", Duration.ofMillis(300));

        assertThat(jobLock.runExclusively(job, Duration.ofMinutes(1), () -> { })).isFalse();

        await().atMost(Duration.ofSeconds(3))
                .until(() -> jobLock.runExclusively(job, Duration.ofMinutes(1), () -> { }));
    }

    private static String uniqueJob() {
        return "test-job-" + UUID.randomUUID();
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
