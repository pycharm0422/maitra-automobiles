package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.Hashing;
import org.springframework.stereotype.Component;

/** Proves that a message really came from Razorpay. */
@Component
class RazorpaySignatures {
    private final AppProperties.Payments settings;

    RazorpaySignatures(AppProperties props) {
        this.settings = props.payments();
    }

    /**
     * Checks the signature that the payment window gives after a payment. Calls Hashing.hmacSha256 and
     * Hashing.matches.
     */
    boolean validPayment(String orderId, String paymentId, String signature) {
        return orderId != null && !settings.keySecret().isBlank()
                && Hashing.matches(Hashing.hmacSha256(settings.keySecret(), orderId + "|" + paymentId), signature);
    }

    /**
     * Checks the signature of a message that Razorpay sent to the server. Calls Hashing.hmacSha256 and
     * Hashing.matches.
     */
    boolean validWebhook(byte[] body, String signature) {
        return !settings.webhookSecret().isBlank()
                && Hashing.matches(Hashing.hmacSha256(settings.webhookSecret(), body), signature);
    }
}
