package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import in.maitraautomobiles.store.Samples;
import java.net.ConnectException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Queue;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The rules around RabbitMQ, without a RabbitMQ. RabbitMqTest uses a real one. */
class RabbitEmailTest {
    private static final EmailMessage EMAIL = new EmailMessage("asha@example.com", "Hello", "Text");

    private final EmailSender sender = mock(EmailSender.class);
    private final RabbitPublisher publisher = mock(RabbitPublisher.class);
    private final RabbitEmailWorker worker = new RabbitEmailWorker(sender, publisher, Samples.settings());

    @Test
    void anEmailGoesToTheQueueAndNotOut() {
        new RabbitEmailQueue(publisher, new DirectEmailQueue(sender)).add(EMAIL);
        verify(publisher).publish(RabbitQueues.TO_SEND, EMAIL, 1, null);
        verifyNoInteractions(sender);
    }

    @Test
    void withoutRabbitMqTheEmailGoesOutDirectly() {
        doThrow(new AmqpConnectException(new ConnectException())).when(publisher).publish(any(), any(), anyInt(), any());
        new RabbitEmailQueue(publisher, new DirectEmailQueue(sender)).add(EMAIL);
        verify(sender).send("asha@example.com", "Hello", "Text");
    }

    @Test
    void aSentEmailIsDone() {
        worker.send(EMAIL, 1);
        verify(sender).send("asha@example.com", "Hello", "Text");
        verifyNoInteractions(publisher);
    }

    @Test
    void aFailedEmailWaitsForItsNextTry() {
        doThrow(new IllegalStateException("down")).when(sender).send(any(), any(), any());
        worker.send(EMAIL, 11);
        verify(publisher).publish(RabbitQueues.WAITING, EMAIL, 12, Duration.ofMinutes(5));
    }

    @Test
    void afterTheLastTryAPersonCanStillReadIt() {
        doThrow(new IllegalStateException("down")).when(sender).send(any(), any(), any());
        worker.send(EMAIL, 12);
        verify(publisher).publish(RabbitQueues.FAILED, EMAIL, 12, null);
    }

    @Test
    void anEmailThatCannotBePutAsideStaysInTheQueue() {
        doThrow(new IllegalStateException("down")).when(sender).send(any(), any(), any());
        doThrow(new AmqpConnectException(new ConnectException())).when(publisher).publish(any(), any(), anyInt(), any());
        assertThatThrownBy(() -> worker.send(EMAIL, 1)).isInstanceOf(AmqpConnectException.class);
    }

    @ParameterizedTest
    @CsvSource({"'',0", "amqp://localhost,3"})
    void theQueuesExistOnlyWhenAnAddressIsSet(String url, int queues) {
        new ApplicationContextRunner().withUserConfiguration(RabbitQueues.class).withPropertyValues("app.rabbitmq-url=" + url)
                .run(c -> assertThat(c.getBeansOfType(Queue.class)).hasSize(queues));
    }
}
