package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import in.maitraautomobiles.store.mail.EmailSender;
import in.maitraautomobiles.store.sms.SmsSender;
import org.junit.jupiter.api.Test;

class CodeSendersTest {
    @Test
    void theEmailHasTheCodeInItsSubjectAndText() {
        var email = mock(EmailSender.class);
        var sender = new EmailCodeSender(email);
        sender.send("asha@example.com", "123456");
        verify(email).send(eq("asha@example.com"), contains("123456"), contains("123456"));
        assertThat(sender.kind()).isEqualTo(Contact.Kind.EMAIL);
    }

    @Test
    void theTextMessageHasTheCodeAndFitsInOneSms() {
        var sms = mock(SmsSender.class);
        var sender = new SmsCodeSender(sms);
        sender.send("+919876543210", "123456");
        var text = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(sms).send(eq("+919876543210"), text.capture());
        assertThat(text.getValue()).contains("123456").hasSizeLessThanOrEqualTo(160);
        assertThat(sender.kind()).isEqualTo(Contact.Kind.MOBILE);
    }
}
