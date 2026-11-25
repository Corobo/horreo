package io.github.corobo.shop.inventory;

import io.github.corobo.shop.inventory.shared.messaging.Destinations;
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

    /**
     * The topic belongs to orders-service; in the tests nobody else creates it.
     */
    @Bean
    NewTopic orderEvents() {
        return TopicBuilder.name(Destinations.ORDER_EVENTS).partitions(1).build();
    }
}
