package in.maitraautomobiles.store.mail;

import in.maitraautomobiles.store.common.AppProperties;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Sends email through Resend's web API, which also works on hosts that block the usual email ports. */
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "resend")
class ResendEmailSender implements ServerEmail {
    private final AppProperties.Mail settings;
    private final RestClient http;

    ResendEmailSender(AppProperties props, RestClient.Builder builder) {
        this.settings = props.mail();
        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = builder.clone().requestFactory(factory).baseUrl("https://api.resend.com").build();
    }

    /** Sends one email by calling Resend's web address with the key. */
    @Override
    public void send(String to, String subject, String text) {
        if (settings.resendKey().isBlank()) {
            throw new IllegalStateException("RESEND_API_KEY is not set");
        }
        http.post().uri("/emails")
                .header("Authorization", "Bearer " + settings.resendKey())
                .body(Map.of("from", settings.from(), "to", List.of(to), "subject", subject, "text", text))
                .retrieve().toBodilessEntity();
    }

    /** Says whether there is a Resend key. */
    @Override
    public boolean ready() {
        return !settings.resendKey().isBlank();
    }

    /** Gives the name for the dashboard. Empty when there is no key. Calls ready. */
    @Override
    public String name() {
        return ready() ? "Resend" : "";
    }
}
