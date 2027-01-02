package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

class DirectEmailQueueTest {
    private final EmailSender sender = mock(EmailSender.class);
    private final DirectEmailQueue queue = new DirectEmailQueue(sender);

    @Test
    void anEmailGoesOutAtOnce() {
        queue.add(new EmailMessage("asha@example.com", "Hello", "Text"));
        verify(sender).send("asha@example.com", "Hello", "Text");
    }

    @Test
    void aFailedEmailStopsNobody() {
        doThrow(new IllegalStateException("down")).when(sender).send(any(), any(), any());
        assertThatCode(() -> queue.add(new EmailMessage("asha@example.com", "Hello", "Text"))).doesNotThrowAnyException();
    }
}
