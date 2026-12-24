package com.olusegunlight.wallet.bank.config;

import com.olusegunlight.wallet.payment.provider.Bank;
import org.springframework.boot.cache.autoconfigure.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.cache.RedisCacheWriter.RedisCacheWriterConfigurer;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.type.TypeFactory;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String BANKS = "banks";

    @Bean
    RedisCacheManagerBuilderCustomizer bankCache(RedisConnectionFactory connectionFactory) {
        JavaType listOfBanks = TypeFactory.createDefaultInstance().constructCollectionType(List.class, Bank.class);
        RedisCacheConfiguration banks = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofHours(24))
                .disableCachingNullValues()
                .serializeValuesWith(SerializationPair.fromSerializer(new JacksonJsonRedisSerializer<>(listOfBanks)));
        RedisCacheWriter writeBeforeReturning = RedisCacheWriter.create(connectionFactory,
                RedisCacheWriterConfigurer::immediateWrites);
        return builder -> builder.cacheWriter(writeBeforeReturning).withCacheConfiguration(BANKS, banks);
    }

}
