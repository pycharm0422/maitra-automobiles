package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

@Component
@ConditionalOnProperty(name = "app.payments.mode", havingValue = "razorpay")
class RazorpayGateway implements PaymentGateway {
    private static final Logger log = LoggerFactory.getLogger(RazorpayGateway.class);

    private final AppProperties.Payments settings;
    private final RestClient http;

    RazorpayGateway(AppProperties props, RestClient.Builder builder) {
        this.settings = props.payments();
        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.http = builder.clone().requestFactory(factory).baseUrl(settings.apiUrl())
                .defaultHeaders(h -> h.setBasicAuth(settings.keyId(), settings.keySecret())).build();
    }

    @Override
    public String mode() {
        return "razorpay";
    }

    @Override
    public String publicKey() {
        return settings.keyId();
    }

    @Override
    public String createOrder(String bookingNumber, long rupees) {
        if (!settings.ready()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Online payment is not set up yet. Please send us an enquiry instead.");
        }
        try {
            JsonNode order = http.post().uri("/v1/orders")
                    .body(Map.of("amount", rupees * 100, "currency", "INR", "receipt", bookingNumber))
                    .retrieve().body(JsonNode.class);
            return order.required("id").asString();
        } catch (RestClientException e) {
            log.error("Razorpay did not create an order for {}", bookingNumber, e);
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "The payment service is not responding. No money was taken. Please try again.");
        }
    }
}
