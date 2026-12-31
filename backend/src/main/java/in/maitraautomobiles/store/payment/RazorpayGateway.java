package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

@Component
@OnPaymentMode("razorpay")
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
        if (!settings.ready()) {
            log.error("Payments need both RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET. One of them is missing.");
        } else {
            log.info("Payments use Razorpay with {} keys.", settings.keyId().startsWith("rzp_live") ? "live" : "test");
        }
    }

    /** Gives the name of Razorpay's payment window. */
    @Override
    public String mode() {
        return "razorpay";
    }

    /** Gives the key id, which browsers may see. */
    @Override
    public String publicKey() {
        return settings.keyId();
    }

    /** Asks Razorpay for an order by calling its web address. The amount goes there in paise. */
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
        } catch (HttpClientErrorException.Unauthorized e) {
            log.error("Razorpay refused the keys. Check RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET, and that they belong together.");
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Razorpay did not accept this store's keys. No money was taken. Please send us an enquiry instead.");
        } catch (RestClientException e) {
            log.error("Razorpay did not create an order for {}", bookingNumber, e);
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "The payment service is not responding. No money was taken. Please try again.");
        }
    }

    /** Recognises the ids that Razorpay gives to its orders. */
    @Override
    public boolean made(String orderId) {
        return orderId.startsWith("order_");
    }
}
