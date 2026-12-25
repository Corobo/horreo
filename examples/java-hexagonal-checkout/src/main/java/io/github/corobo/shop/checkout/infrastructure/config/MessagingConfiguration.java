package io.github.corobo.shop.checkout.infrastructure.config;

import io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging.InvalidEventException;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.LoggingProducerListener;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Messaging setup: the topics of this service, and the retries and dead letters of every listener.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
            @Value("${messaging.consumer.retries:2}") int retries) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> new TopicPartition(record.topic() + ".checkout.dlt", -1));
        var backOff = new ExponentialBackOff(1000, 2);
        backOff.setMaxAttempts(retries);
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidEventException.class);
        return handler;
    }

    /** Logs the topic and the error of a record that cannot be sent, without its key and its value. */
    @Bean
    LoggingProducerListener<Object, Object> kafkaProducerListener() {
        var listener = new LoggingProducerListener<Object, Object>();
        listener.setIncludeContents(false);
        return listener;
    }

    @Bean
    NewTopic checkoutEventsTopic() {
        return TopicBuilder.name(Destinations.CHECKOUT_EVENTS).partitions(3).build();
    }

    @Bean
    NewTopic checkoutEventsDeadLetters() {
        return TopicBuilder.name(Destinations.CHECKOUT_EVENTS + ".checkout.dlt").partitions(1).build();
    }

    @Bean
    NewTopic stockEventsDeadLetters() {
        return TopicBuilder.name(Destinations.STOCK_EVENTS + ".checkout.dlt").partitions(1).build();
    }

    @Bean
    NewTopic paymentEventsDeadLetters() {
        return TopicBuilder.name(Destinations.PAYMENT_EVENTS + ".checkout.dlt").partitions(1).build();
    }
}
