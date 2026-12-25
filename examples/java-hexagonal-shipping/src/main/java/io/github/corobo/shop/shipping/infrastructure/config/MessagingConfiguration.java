package io.github.corobo.shop.shipping.infrastructure.config;

import io.github.corobo.shop.shipping.infrastructure.adapter.messaging.Destinations;
import java.sql.SQLException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.retry.ImmediateRequeueMessageRecoverer;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.CannotCreateTransactionException;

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

    @Bean
    MessageRecoverer rabbitMessageRecoverer() {
        var requeue = new ImmediateRequeueMessageRecoverer();
        var deadLetter = new RejectAndDontRequeueRecoverer();
        return (message, cause) -> {
            // Back to the queue, until the database is.
            if (databaseOutage(cause)) {
                requeue.recover(message, cause);
            } else {
                deadLetter.recover(message, cause);
            }
        };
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
