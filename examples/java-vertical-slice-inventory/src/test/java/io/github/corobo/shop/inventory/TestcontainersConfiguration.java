package io.github.corobo.shop.inventory;

import io.github.corobo.shop.inventory.shared.messaging.Destinations;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.config.TopicBuilder;
import org.testcontainers.kafka.KafkaContainer;

/**
 * What the tests that start the whole application need: the database and the containers of other add-ons.
 */
@TestConfiguration(proxyBeanMethods = false)
@Import(DatabaseConfiguration.class)
public class TestcontainersConfiguration {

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
