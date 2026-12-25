package io.github.corobo.shop.orders.infrastructure.config;

import io.github.corobo.shop.orders.infrastructure.adapter.messaging.Destinations;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.support.LoggingProducerListener;

/**
 * Topics this service publishes to. Spring Boot creates them at startup if they do not exist.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    /** Logs the topic and the error of a record that cannot be sent, without its key and its value. */
    @Bean
    LoggingProducerListener<Object, Object> kafkaProducerListener() {
        var listener = new LoggingProducerListener<Object, Object>();
        listener.setIncludeContents(false);
        return listener;
    }

    @Bean
    NewTopic orderEventsTopic() {
        return TopicBuilder.name(Destinations.ORDER_EVENTS).partitions(3).build();
    }
}
