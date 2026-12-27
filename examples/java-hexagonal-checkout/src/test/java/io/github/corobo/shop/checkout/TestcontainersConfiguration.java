package io.github.corobo.shop.checkout;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.Destinations;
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
