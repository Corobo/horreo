package io.github.corobo.shop.shipping.infrastructure.config;

import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.Destinations;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ topology of this service: its queue on the order events exchange, and the dead letters of that queue.
 */
@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    @Bean
    TopicExchange orderEventsExchange() {
        return new TopicExchange(Destinations.ORDER_EVENTS, true, false);
    }

    @Bean
    Queue orderEventsQueue() {
        return QueueBuilder.durable(Destinations.ORDER_EVENTS_QUEUE)
                .deadLetterExchange(Destinations.DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(Destinations.ORDER_EVENTS_DEAD_LETTERS)
                .build();
    }

    @Bean
    Binding orderEventsBinding(Queue orderEventsQueue, TopicExchange orderEventsExchange) {
        return BindingBuilder.bind(orderEventsQueue).to(orderEventsExchange).with("io.github.corobo.shop.orders.#");
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(Destinations.DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    Queue orderEventsDeadLetterQueue() {
        return QueueBuilder.durable(Destinations.ORDER_EVENTS_DEAD_LETTERS).build();
    }

    @Bean
    Binding orderEventsDeadLetterBinding(Queue orderEventsDeadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(orderEventsDeadLetterQueue).to(deadLetterExchange)
                .with(Destinations.ORDER_EVENTS_DEAD_LETTERS);
    }
}
