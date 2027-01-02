package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.AppProperties;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Emails through a real RabbitMQ. It needs one of its own, whose address is in TEST_RABBITMQ_URL. */
@EnabledIfEnvironmentVariable(named = "TEST_RABBITMQ_URL", matches = ".+")
@SpringBootTest(classes = RabbitMqTest.Parts.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"spring.profiles.active=test", "app.rabbitmq-url=${TEST_RABBITMQ_URL}"})
class RabbitMqTest {
    private static final EmailMessage EMAIL = new EmailMessage("asha@example.com", "Booking confirmed", "Price ₹1,05,000");
    private static final long SOON = 10_000;

    @Import({RabbitAutoConfiguration.class, RabbitQueues.class, RabbitPublisher.class, RabbitEmailQueue.class, DirectEmailQueue.class,
            RabbitEmailWorker.class})
    static class Parts {
        /** Gives settings with a wait of a moment in place of five minutes. */
        @Bean
        AppProperties settings() {
            var s = new Samples.Settings();
            s.retryWait = Duration.ofMillis(200);
            return s.build();
        }
    }

    @Autowired EmailQueue queue;
    @Autowired RabbitPublisher publisher;
    @Autowired AmqpAdmin admin;
    @Autowired RabbitTemplate rabbit;
    @MockitoBean EmailSender sender;

    @BeforeEach
    void emptyQueues() {
        admin.initialize();
        admin.purgeQueue(RabbitQueues.WAITING);
        admin.purgeQueue(RabbitQueues.FAILED);
    }

    @Test
    void anEmailPassesThroughRabbitMq() {
        assertThat(queue).isInstanceOf(RabbitEmailQueue.class);
        queue.add(EMAIL);
        verify(sender, timeout(SOON)).send("asha@example.com", "Booking confirmed", "Price ₹1,05,000");
    }

    @Test
    void aFailedEmailComesBackAfterAWhile() {
        doThrow(new IllegalStateException("down")).doThrow(new IllegalStateException("down")).doNothing().when(sender).send(any(), any(), any());
        queue.add(EMAIL);
        verify(sender, timeout(SOON).times(3)).send(eq("asha@example.com"), any(), any());
    }

    @Test
    void anEmailThatNeverGoesOutIsKept() {
        doThrow(new IllegalStateException("down")).when(sender).send(any(), any(), any());
        publisher.publish(RabbitQueues.TO_SEND, EMAIL, RabbitEmailWorker.TRIES, null);
        assertThat(rabbit.receive(RabbitQueues.FAILED, SOON)).satisfies(m -> assertThat(new String(m.getBody(), StandardCharsets.UTF_8))
                .contains("asha@example.com", "Booking confirmed", "Price ₹1,05,000"));
    }

    @Test
    void aQueueThatTheHostDeletedIsMadeAgain() {
        admin.deleteQueue(RabbitQueues.WAITING);
        doThrow(new IllegalStateException("down")).doNothing().when(sender).send(any(), any(), any());
        queue.add(EMAIL);
        verify(sender, timeout(SOON).times(2)).send(any(), any(), any());
    }
}
