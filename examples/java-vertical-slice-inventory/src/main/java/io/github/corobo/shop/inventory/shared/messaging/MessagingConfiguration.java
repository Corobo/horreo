package io.github.corobo.shop.inventory.shared.messaging;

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
 * Retries and dead letters of every Kafka listener of this service.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
            @Value("${messaging.consumer.retries:2}") int retries) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka,
                (record, exception) -> new TopicPartition(record.topic() + ".inventory.dlt", -1));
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
    NewTopic orderEventsDeadLetters() {
        return TopicBuilder.name(Destinations.ORDER_EVENTS_DEAD_LETTERS).partitions(1).build();
    }
}
