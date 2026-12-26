package io.github.corobo.shop.checkout.infrastructure.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.support.ProducerListener;

/**
 * A Kafka that does not answer does not hold a run of the relay for longer than its lock.
 */
class KafkaMessageSenderTest {

    @Test
    void givesUpInTimeWhenKafkaDoesNotAnswer() throws Exception {
        var failed = new ArrayList<String>();
        var listener = new ProducerListener<Object, Object>() {
            @Override
            public void onError(ProducerRecord<Object, Object> record, RecordMetadata metadata, Exception exception) {
                failed.add(record.topic());
            }
        };
        KafkaMessageSender sender;
        Duration took;
        try (var silent = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) { // accepts and never answers
            sender = new KafkaMessageSender(new DefaultKafkaProducerFactory<>(Map.of(
                    ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "127.0.0.1:" + silent.getLocalPort(),
                    ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                    ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class)), listener);
            var start = System.nanoTime();
            assertThatThrownBy(() -> sender.send(
                    new OutboxMessage(UUID.randomUUID(), "sender-test.v1", "some-id", "some-topic", "{}")))
                    .hasStackTraceContaining("TimeoutException");
            took = Duration.ofNanos(System.nanoTime() - start);
        }
        sender.close();

        assertThat(took).isLessThan(Duration.ofSeconds(20));
        assertThat(failed).containsExactly("some-topic"); // the listener of the service, which logs no contents
    }
}
