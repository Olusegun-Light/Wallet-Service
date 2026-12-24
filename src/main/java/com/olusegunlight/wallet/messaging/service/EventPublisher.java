package com.olusegunlight.wallet.messaging.service;

import com.olusegunlight.wallet.messaging.config.MessagingConfig;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class EventPublisher {

    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final RabbitTemplate rabbit;

    public EventPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publish(String routingKey, String messageId, Object payload) {
        CorrelationData correlation = new CorrelationData(messageId);
        rabbit.convertAndSend(MessagingConfig.EVENTS_EXCHANGE, routingKey, payload,
                message -> {
                    message.getMessageProperties().setMessageId(messageId);
                    return message;
                }, correlation);
        CorrelationData.Confirm confirm = awaitConfirm(correlation);
        if(!confirm.ack()) {
            throw new EventPublishException("Broker refused " + messageId + ": " + confirm.reason());
        }

        if (correlation.getReturned() != null) {
            throw new EventPublishException("No queue is bound for routing key " + routingKey);
        }
    }

    private CorrelationData.Confirm awaitConfirm(CorrelationData correlation) {
        try {
            return correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EventPublishException("Interrupted while waiting for the broker", ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new EventPublishException("No confirm from the broker for " + correlation.getId(), ex);
        }
    }
}
