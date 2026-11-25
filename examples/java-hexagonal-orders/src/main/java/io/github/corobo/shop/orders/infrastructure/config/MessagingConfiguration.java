package io.github.corobo.shop.orders.infrastructure.config;

import io.github.corobo.shop.orders.infrastructure.adapter.messaging.Destinations;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Topics this service publishes to. Spring Boot creates them at startup if they do not exist.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    NewTopic orderEventsTopic() {
        return TopicBuilder.name(Destinations.ORDER_EVENTS).partitions(3).build();
    }
}
