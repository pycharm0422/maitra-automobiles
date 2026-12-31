package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingPayments;
import in.maitraautomobiles.store.common.ApiException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Razorpay calls this directly, so a payment counts even if the customer closed the browser. */
@RestController
@OnPaymentMode("razorpay")
class RazorpayWebhookController {
    private static final Logger log = LoggerFactory.getLogger(RazorpayWebhookController.class);

    private final PaymentService payments;
    private final BookingPayments bookings;
    private final RazorpaySignatures signatures;
    private final JsonMapper json;

    RazorpayWebhookController(PaymentService payments, BookingPayments bookings, RazorpaySignatures signatures,
                              JsonMapper json) {
        this.payments = payments;
        this.bookings = bookings;
        this.signatures = signatures;
        this.json = json;
    }

    /**
     * Reads a message from Razorpay and finds its booking. Refuses a message with a wrong signature. Calls
     * RazorpaySignatures.validWebhook, BookingPayments.byProviderOrder and handle.
     */
    @PostMapping("/api/webhooks/razorpay")
    void receive(@RequestBody byte[] body,
                 @RequestHeader(name = "X-Razorpay-Signature", required = false) String signature) {
        if (!signatures.validWebhook(body, signature)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Wrong signature.");
        }
        JsonNode event = json.readTree(body);
        String type = event.path("event").asString("");
        JsonNode payment = event.path("payload").path("payment").path("entity");
        Optional<Booking> booking = bookings.byProviderOrder(payment.path("order_id").asString(""));
        if (booking.isEmpty()) {
            log.info("Ignored a Razorpay {} event for an unknown order", type);
            return;
        }
        handle(type, payment, booking.get());
    }

    /**
     * Confirms or records the payment in the message. Checks the amount first. Calls PaymentService.succeeded and
     * PaymentService.failed.
     */
    private void handle(String type, JsonNode payment, Booking b) {
        String id = payment.required("id").asString();
        String method = payment.path("method").asString(null);
        switch (type) {
            case "payment.captured", "order.paid" -> {
                if (payment.path("amount").asLong() != b.depositTotal() * 100) {
                    log.error("Payment {} for {} has an unexpected amount", id, b.number());
                    return;
                }
                payments.succeeded(b, id, method);
            }
            case "payment.failed" ->
                    payments.failed(b, id, method, payment.path("error_description").asString("Payment failed"));
            default -> { }
        }
    }
}
