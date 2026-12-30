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

    boolean validPayment(String orderId, String paymentId, String signature) {
        return orderId != null && !settings.keySecret().isBlank()
                && Hashing.matches(Hashing.hmacSha256(settings.keySecret(), orderId + "|" + paymentId), signature);
    }

    boolean validWebhook(byte[] body, String signature) {
        return !settings.webhookSecret().isBlank()
                && Hashing.matches(Hashing.hmacSha256(settings.webhookSecret(), body), signature);
    }
}
