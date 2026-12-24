package com.olusegunlight.wallet.messaging.config;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitListenerRetrySettingsCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class MessagingConfig {

    public static final String EVENTS_EXCHANGE = "wallet.events";
    public static final String DEAD_LETTER_EXCHANGE = "wallet.events.dlx";
    public static final String NOTIFICATIONS_QUEUE = "wallet.notifications";
    public static final String NOTIFICATIONS_DLQ = "wallet.notifications.dlq";
    public static final String PAYMENT_CREDITED = "payment.creadited";

    @Bean
    TopicExchange eventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE);
    }

    @Bean
    Queue notificationsQueue() {
        return QueueBuilder.durable(NOTIFICATIONS_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(NOTIFICATIONS_DLQ)
                .build();
    }

    @Bean
    Queue notificationsDeadLetterQueue() {
        return QueueBuilder.durable(NOTIFICATIONS_DLQ).build();
    }

    @Bean
    Binding notificationsBinding(Queue  notificationsQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(notificationsQueue).to(eventsExchange).with(PAYMENT_CREDITED);
    }

    @Bean
    Binding notifiationsDeadLetterBinding(Queue notificationsDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(notificationsDeadLetterQueue).to(deadLetterExchange).with(NOTIFICATIONS_DLQ);
    }

    @Bean
    MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    RabbitListenerRetrySettingsCustomizer neverRetryRejectedMessages() {
        return settings -> settings.setExceptionExcludes(List.of(AmqpRejectAndDontRequeueException.class));
    }
}
