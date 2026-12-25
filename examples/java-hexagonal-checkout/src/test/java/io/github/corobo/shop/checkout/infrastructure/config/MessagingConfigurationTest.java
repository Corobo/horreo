package io.github.corobo.shop.checkout.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.kafka.clients.producer.MockProducer;
import org.apache.kafka.common.errors.RecordTooLargeException;
import org.apache.kafka.common.serialization.Serializer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.kafka.autoconfigure.KafkaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.mock.MockProducerFactory;

/**
 * What the log says of a record that cannot be sent.
 */
@SpringBootTest(classes = {MessagingConfiguration.class, MessagingConfigurationTest.FailingProducer.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.kafka.admin.auto-create=false")
@ImportAutoConfiguration(KafkaAutoConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class MessagingConfigurationTest {

    @Autowired
    KafkaTemplate<String, String> kafka;

    @Autowired
    MockProducer<Object, Object> producer;

    @Test
    void logsARecordThatCannotBeSentWithoutItsContents(CapturedOutput output) {
        var sent = kafka.send("some-topic", "the-key", "the-value");
        producer.errorNext(new RecordTooLargeException("too large"));

        assertThat(sent).isCompletedExceptionally();
        assertThat(output).contains("Exception thrown when sending a message to topic some-topic")
                .doesNotContain("the-key", "the-value");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingProducer {

        @Bean
        MockProducer<Object, Object> producer() {
            Serializer<Object> nothing = (topic, data) -> new byte[0];
            return new MockProducer<>(false, null, nothing, nothing);
        }

        @Bean
        ProducerFactory<Object, Object> producerFactory(MockProducer<Object, Object> producer) {
            return new MockProducerFactory<>(() -> producer);
        }
    }
}
