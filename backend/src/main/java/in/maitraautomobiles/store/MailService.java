package in.maitraautomobiles.store;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Sends email through Resend's web API, because free hosts block the usual email ports. */
@Service
class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final AppProperties props;
    private final RestClient http;

    MailService(AppProperties props, RestClient.Builder builder) {
        this.props = props;
        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = builder.clone().requestFactory(factory).baseUrl("https://api.resend.com").build();
    }

    void sendLoginCode(String to, String code) {
        try {
            send(to, code + " is your Maitra Automobiles login code",
                    "Your login code is " + code + ".\n\nIt works for 10 minutes. If you did not ask for it, "
                            + "you can ignore this email.");
        } catch (RestClientException | IllegalStateException e) {
            log.error("Could not send a login code", e);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not send the email just now. Please try again in a few minutes.");
        }
    }

    /** A booking must stand even when its email fails, so problems are only logged. */
    void sendQuietly(String to, String subject, String text) {
        try {
            send(to, subject, text);
        } catch (RuntimeException e) {
            log.error("Could not send the email \"{}\"", subject, e);
        }
    }

    private void send(String to, String subject, String text) {
        if (props.mail().mode().equals("log")) {
            log.info("EMAIL to {}\nSubject: {}\n{}", to, subject, text);
            return;
        }
        if (props.mail().resendKey().isBlank()) {
            throw new IllegalStateException("RESEND_API_KEY is not set");
        }
        http.post().uri("/emails")
                .header("Authorization", "Bearer " + props.mail().resendKey())
                .body(Map.of("from", props.mail().from(), "to", List.of(to), "subject", subject, "text", text))
                .retrieve().toBodilessEntity();
    }
}
