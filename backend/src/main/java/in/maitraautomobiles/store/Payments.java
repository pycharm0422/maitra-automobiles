package in.maitraautomobiles.store;

import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Razorpay, plus a pretend gateway for trying the store without an account. */
@Service
class Payments {
    private static final Logger log = LoggerFactory.getLogger(Payments.class);

    /** What the browser needs to open the payment window. The amount is in paise, as Razorpay expects. */
    record Checkout(String mode, String keyId, String orderId, long amount, String bookingNumber) {}

    private final AppProperties props;
    private final Bookings bookings;
    private final MailService mail;
    private final JsonMapper json;
    private final RestClient http;

    Payments(AppProperties props, Bookings bookings, MailService mail, JsonMapper json, RestClient.Builder builder) {
        this.props = props;
        this.bookings = bookings;
        this.mail = mail;
        this.json = json;
        var factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.http = builder.clone().requestFactory(factory).baseUrl(props.payments().apiUrl())
                .defaultHeaders(h -> h.setBasicAuth(props.payments().keyId(), props.payments().keySecret())).build();
        if (props.payments().demo()) {
            log.warn("Payments are in DEMO mode. No real money is collected.");
        }
    }

    Checkout start(String number, long userId) {
        if (!props.payments().ready()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Online payment is not set up yet. Please send us an enquiry instead.");
        }
        Bookings.Row b = bookings.prepareForPayment(number, userId);
        String orderId = b.providerOrderId();
        if (orderId == null) {
            orderId = props.payments().demo() ? "demo_" + UUID.randomUUID() : createRazorpayOrder(b);
            bookings.saveProviderOrder(b.id(), orderId);
        }
        return new Checkout(props.payments().mode(), props.payments().keyId(), orderId, b.depositTotal() * 100, number);
    }

    private String createRazorpayOrder(Bookings.Row b) {
        try {
            JsonNode order = http.post().uri("/v1/orders")
                    .body(Map.of("amount", b.depositTotal() * 100, "currency", "INR", "receipt", b.number()))
                    .retrieve().body(JsonNode.class);
            return order.required("id").asString();
        } catch (RestClientException e) {
            log.error("Razorpay did not create an order for {}", b.number(), e);
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "The payment service is not responding. No money was taken. Please try again.");
        }
    }

    /** The signature proves that Razorpay accepted this payment for this order. */
    void confirmFromBrowser(String number, long userId, String paymentId, String signature) {
        requireRazorpay();
        Bookings.Row b = bookings.find(number, userId);
        String expected = Hashing.hmacSha256(props.payments().keySecret(), b.providerOrderId() + "|" + paymentId);
        if (b.providerOrderId() == null || !Hashing.matches(expected, signature)) {
            log.warn("Rejected a payment with a wrong signature for {}", number);
            throw ApiException.badRequest("We could not verify this payment. If money was taken, please contact us.");
        }
        paid(b, paymentId, null);
    }

    void failedFromBrowser(String number, long userId, String paymentId, String reason) {
        requireRazorpay();
        Bookings.Row b = bookings.find(number, userId);
        if (b.paidAt() == null) {
            bookings.markFailed(b.id(), paymentId, null, reason);
        }
    }

    /** Razorpay calls this directly, so a payment counts even if the customer closed the browser. */
    void webhook(byte[] body, String signature) {
        String secret = props.payments().webhookSecret();
        if (props.payments().demo() || secret.isBlank()
                || !Hashing.matches(Hashing.hmacSha256(secret, body), signature)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong signature.");
        }
        JsonNode event = json.readTree(new String(body, StandardCharsets.UTF_8));
        String type = event.path("event").asString("");
        JsonNode payment = event.path("payload").path("payment").path("entity");
        Bookings.Row b = bookings.byProviderOrder(payment.path("order_id").asString(""));
        if (b == null) {
            log.info("Ignored a Razorpay {} event for an unknown order", type);
            return;
        }
        String id = payment.required("id").asString();
        String method = payment.path("method").asString(null);
        switch (type) {
            case "payment.captured", "order.paid" -> {
                if (payment.path("amount").asLong() != b.depositTotal() * 100) {
                    log.error("Payment {} for {} has an unexpected amount", id, b.number());
                    return;
                }
                paid(b, id, method);
            }
            case "payment.failed" -> bookings.markFailed(b.id(), id, method,
                    payment.path("error_description").asString("Payment failed"));
            default -> { }
        }
    }

    void demo(String number, long userId, boolean success) {
        if (!props.payments().demo()) {
            throw ApiException.notFound("This page");
        }
        Bookings.Row b = bookings.find(number, userId);
        if (b.providerOrderId() == null) {
            throw ApiException.badRequest("Start the payment first.");
        }
        String paymentId = "demo_pay_" + UUID.randomUUID().toString().substring(0, 8);
        if (success) {
            paid(b, paymentId, "demo");
        } else if (b.paidAt() == null) {
            bookings.markFailed(b.id(), paymentId, "demo", "The bank declined the payment (demo).");
        }
    }

    private void paid(Bookings.Row before, String paymentId, String method) {
        if (!bookings.markPaid(before.id(), paymentId, method)) {
            return;
        }
        Bookings.Row b = bookings.find(before.number(), null);
        String items = bookings.items(b.id()).stream()
                .map(i -> "- " + i.vehicleName() + ", price " + rupees(i.price()))
                .collect(Collectors.joining("\n"));
        String summary = items + "\n\nDeposit paid: " + rupees(b.depositTotal())
                + "\nBalance due: " + rupees(b.priceTotal() - b.depositTotal());
        mail.sendQuietly(b.email(), "Booking " + b.number() + " is confirmed",
                "Hello " + b.customerName() + ",\n\nYour booking is confirmed.\n\n" + summary
                        + "\n\nWe will call you on " + b.phone() + " about the balance and delivery.\n\n"
                        + "See your booking: " + props.baseUrl() + "/bookings/" + b.number()
                        + "\n\nMaitra Automobiles");
        for (String admin : props.adminEmails()) {
            mail.sendQuietly(admin, "New booking " + b.number() + (b.attention() == null ? "" : " needs attention"),
                    b.customerName() + ", " + b.phone() + ", " + b.city() + "\n\n" + summary
                            + (b.attention() == null ? "" : "\n\nNeeds attention: " + b.attention())
                            + "\n\n" + props.baseUrl() + "/admin/bookings");
        }
    }

    private void requireRazorpay() {
        if (props.payments().demo() || !props.payments().ready()) {
            throw ApiException.notFound("This page");
        }
    }

    static String rupees(long amount) {
        return "\u20B9" + NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(amount);
    }
}
