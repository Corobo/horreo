package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.corobo.shop.checkout.infrastructure.adapter.messaging.EventEnvelope;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Sends outbox messages to Kafka, keyed by subject so that events of one aggregate stay in order.
 */
@Component
class KafkaMessageSender implements MessageSender {

    private final KafkaTemplate<String, String> kafka;

    KafkaMessageSender(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    @Override
    public void send(OutboxMessage message) throws Exception {
        var record = new ProducerRecord<>(message.destination(), message.subject(), message.payload());
        record.headers().add("content-type", EventEnvelope.MEDIA_TYPE.getBytes(UTF_8));
        kafka.send(record).get(10, TimeUnit.SECONDS);
    }
}
