package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.maitraautomobiles.store.Samples;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** The two ways of sending that MAIL_MODE chooses: Resend and the log. */
@ExtendWith(OutputCaptureExtension.class)
class ServerEmailTest {
    private final List<String> calls = new ArrayList<>();

    /** Makes the Resend sender. Nothing leaves this computer, because the reply is made here. */
    private ResendEmailSender resend(String key, HttpStatus reply) {
        var s = new Samples.Settings();
        s.resendKey = key;
        return new ResendEmailSender(s.build(), RestClient.builder().requestInterceptor((request, body, next) -> {
            calls.add(request.getURI() + " " + request.getHeaders().getFirst("Authorization") + " " + new String(body, StandardCharsets.UTF_8));
            return new MockClientHttpResponse(new byte[0], reply);
        }));
    }

    @Test
    void resendGetsTheEmailWithTheKey() {
        ResendEmailSender sender = resend("re_1", HttpStatus.OK);
        sender.send("a@example.com", "Hello", "Text");
        assertThat(calls).singleElement().asString().startsWith("https://api.resend.com/emails Bearer re_1 ")
                .contains("\"to\":[\"a@example.com\"]", "\"subject\":\"Hello\"", "\"text\":\"Text\"", "no-reply@example.com");
        assertThat(sender.ready()).isTrue();
        assertThat(sender.name()).isEqualTo("Resend");
    }

    @Test
    void aRefusalOrAMissingKeyIsAnError() {
        assertThatThrownBy(() -> resend("re_1", HttpStatus.FORBIDDEN).send("a@example.com", "Hello", "Text")).isInstanceOf(RestClientException.class);
        ResendEmailSender without = resend("", HttpStatus.OK);
        assertThatThrownBy(() -> without.send("a@example.com", "Hello", "Text")).hasMessageContaining("RESEND_API_KEY");
        assertThat(without.ready()).isFalse();
        assertThat(without.name()).isEmpty();
    }

    @Test
    void theLogShowsTheEmailAndSaysThatNobodyReceivesIt(CapturedOutput log) {
        var sender = new LogEmailSender();
        sender.send("a@example.com", "Hello", "Text");
        assertThat(log).contains("EMAIL to a@example.com", "Subject: Hello", "Text");
        assertThat(sender.ready()).isTrue();
        assertThat(sender.name()).contains("nobody receives them");
    }
}
