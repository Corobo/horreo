package io.github.corobo.shop.checkout;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Containers for the integration tests. Spring Boot connects to them through {@code @ServiceConnection}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:18.7-alpine");
    }

    @Bean
    @ServiceConnection
    KafkaContainer kafka() {
        return new KafkaContainer("apache/kafka:4.4.0");
    }

    // Topics owned by the inventory and payment services, which this service sends to and reads from.

    @Bean
    NewTopic stockEvents() {
        return TopicBuilder.name(Destinations.STOCK_EVENTS).partitions(1).build();
    }

    @Bean
    NewTopic paymentEvents() {
        return TopicBuilder.name(Destinations.PAYMENT_EVENTS).partitions(1).build();
    }

    @Bean
    NewTopic stockCommands() {
        return TopicBuilder.name(Destinations.STOCK_COMMANDS).partitions(1).build();
    }

    @Bean
    NewTopic paymentCommands() {
        return TopicBuilder.name(Destinations.PAYMENT_COMMANDS).partitions(1).build();
    }
}
