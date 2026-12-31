package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.common.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;

class AdminEmailControllerTest {
    private final GmailSettings settings = mock(GmailSettings.class);
    private final GmailSender gmail = mock(GmailSender.class);
    private final ServerEmail server = mock(ServerEmail.class);
    private final AdminEmailController controller = new AdminEmailController(settings, gmail, server);

    @BeforeEach
    void nothingSetUp() {
        when(settings.current()).thenReturn(Optional.empty());
        when(settings.fromDashboard()).thenReturn(Optional.empty());
        when(server.name()).thenReturn("Resend");
    }

    @Test
    void anAccountIsTestedBeforeItIsSaved() {
        var account = new GmailAccount("store@gmail.com", "abcd");
        controller.change(new AdminEmailController.Input("store@gmail.com", "abcd"));
        var order = org.mockito.Mockito.inOrder(gmail, settings);
        order.verify(gmail).send(org.mockito.ArgumentMatchers.eq(account), org.mockito.ArgumentMatchers.eq("store@gmail.com"), any(), any());
        order.verify(settings).save(account);
    }

    @Test
    void nothingIsSavedWhenGmailRefusesOrIsDown() {
        doThrow(new MailAuthenticationException("no")).when(gmail).send(any(), any(), any(), any());
        assertThatThrownBy(() -> controller.change(new AdminEmailController.Input("store@gmail.com", "x")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST));
        doThrow(new MailSendException("down")).when(gmail).send(any(), any(), any(), any());
        assertThatThrownBy(() -> controller.change(new AdminEmailController.Input("store@gmail.com", "x")))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_GATEWAY));
        verify(settings, never()).save(any());
    }

    @Test
    void theViewNeverShowsThePassword() {
        var account = Optional.of(new GmailAccount("store@gmail.com", "topsecret"));
        when(settings.current()).thenReturn(account);
        when(settings.fromDashboard()).thenReturn(account);
        assertThat(controller.view()).isEqualTo(new AdminEmailController.View("store@gmail.com", true, "Resend"));
        controller.remove();
        verify(settings).remove();
    }
}
