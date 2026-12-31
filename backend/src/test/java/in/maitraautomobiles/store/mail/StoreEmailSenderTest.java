package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class StoreEmailSenderTest {
    private final GmailSettings settings = mock(GmailSettings.class);
    private final GmailSender gmail = mock(GmailSender.class);
    private final ServerEmail server = mock(ServerEmail.class);
    private final StoreEmailSender sender = new StoreEmailSender(settings, gmail, server);

    @Test
    void gmailIsUsedWhenThereIsAnAccount() {
        var account = new GmailAccount("store@gmail.com", "x");
        when(settings.current()).thenReturn(Optional.of(account));
        sender.send("a@example.com", "Hello", "Text");
        verify(gmail).send(account, "a@example.com", "Hello", "Text");
        verify(server, never()).send(any(), any(), any());
        assertThat(sender.ready()).isTrue();
    }

    @Test
    void otherwiseTheServersOwnWayIsUsed() {
        when(settings.current()).thenReturn(Optional.empty());
        assertThat(sender.ready()).isFalse();
        when(server.ready()).thenReturn(true);
        assertThat(sender.ready()).isTrue();
        sender.send("a@example.com", "Hello", "Text");
        verify(server).send("a@example.com", "Hello", "Text");
        verifyNoInteractions(gmail);
    }
}
