package io.github.corobo.shop.checkout.infrastructure.config;

import io.github.corobo.shop.checkout.infrastructure.adapter.in.messaging.InvalidEventException;
import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import java.sql.SQLException;
import java.util.List;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.LoggingProducerListener;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Messaging setup: the topics of this service, and the retries and dead letters of every listener.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    private static final Logger log = LoggerFactory.getLogger(MessagingConfiguration.class);

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafka,
            @Value("${messaging.consumer.retries:2}") int retries) {
        var recoverer = new DeadLetterPublishingRecoverer(kafka, (record, exception) -> {
            log.error("Dead letter: {}-{}@{}", record.topic(), record.partition(), record.offset());
            return new TopicPartition(record.topic() + ".checkout.dlt", -1);
        });
        var backOff = new ExponentialBackOff(1000, 2);
        backOff.setMaxAttempts(retries);
        var handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(InvalidEventException.class);
        handler.setBackOffFunction((record, exception) -> switch (exception) {
            // Wait for the database, however long it takes.
            case Exception _ when databaseOutage(exception) -> new FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS);
            // A value the domain refuses: it can never pass.
            case IllegalArgumentException _ -> new FixedBackOff(0, 0);
            default -> null; // the back-off above
        });
        // An outage is not counted: a failure of another kind after it gets its own retries.
        handler.setRetryListeners((record, exception, attempt) -> {
            if (databaseOutage(exception)) {
                handler.clearThreadStateFor(List.of(new TopicPartition(record.topic(), record.partition())));
            }
        });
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

    /** The database cannot be reached (no transaction opens) or its disk is full (53100): no event can pass. */
    private static boolean databaseOutage(Throwable exception) {
        for (var cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof CannotCreateTransactionException
                    || cause instanceof SQLException sql && "53100".equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }
}
