package com.olusegunlight.wallet;

import com.olusegunlight.wallet.ledger.FakeLedgerConfiguration;
import com.olusegunlight.wallet.payment.FakePaymentProviderConfiguration;
import com.olusegunlight.wallet.support.TestClockConfiguration;
import com.olusegunlight.wallet.support.TestUsers;
import com.redis.testcontainers.RedisContainer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
@Import({FakeLedgerConfiguration.class, FakePaymentProviderConfiguration.class, TestClockConfiguration.class,
        TestUsers.class})
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine"));
    }

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitContainer() {
        return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4.2-management-alpine"));
    }

    @Bean
    @ServiceConnection
    RedisContainer redisContainer() {
        return new RedisContainer(DockerImageName.parse("redis:8.6"));
    }

}
