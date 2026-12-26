package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import jakarta.annotation.PreDestroy;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.support.ProducerListener;
import org.springframework.stereotype.Component;

/**
 * Sends outbox messages to Kafka, keyed by subject so that events of one aggregate stay in order. Its producer is its
 * own: it gives a record up before the relay does, and the rest of the service keeps the timeouts of Kafka.
 */
@Component
class KafkaMessageSender implements MessageSender {

    private static final Map<String, Object> TIMEOUTS = Map.of(
            ProducerConfig.MAX_BLOCK_MS_CONFIG, 10_000,
            ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 8_000,
            ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 9_000);

    private final KafkaTemplate<Object, Object> kafka;

    KafkaMessageSender(ProducerFactory<Object, Object> producers, ProducerListener<Object, Object> listener) {
        this.kafka = new KafkaTemplate<>(producers, TIMEOUTS);
        this.kafka.setProducerListener(listener);
    }

    @Override
    public void send(OutboxMessage message) throws Exception {
        var record = new ProducerRecord<Object, Object>(message.destination(), message.subject(), message.payload());
        record.headers().add("content-type", EventEnvelope.MEDIA_TYPE.getBytes(UTF_8));
        kafka.send(record).get(10, TimeUnit.SECONDS);
    }

    @PreDestroy
    void close() {
        kafka.destroy(); // Spring closes only the producers of its own beans
    }
}
