package in.maitraautomobiles.store.payment;

import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** A pretend company for trying the store without an account. No money moves. */
@Component
@OnPaymentMode("demo")
class DemoGateway implements PaymentGateway {
    DemoGateway() {
        LoggerFactory.getLogger(DemoGateway.class).warn("Payments are pretend. To see Razorpay, set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET.");
    }

    /** Gives the name of the pretend payment screen. */
    @Override
    public String mode() {
        return "demo";
    }

    /** Gives an empty key, because there is no company. */
    @Override
    public String publicKey() {
        return "";
    }

    /** Makes up an order id. */
    @Override
    public String createOrder(String bookingNumber, long rupees) {
        return "demo_" + UUID.randomUUID();
    }

    /** Recognises the ids that this class makes up. */
    @Override
    public boolean made(String orderId) {
        return orderId.startsWith("demo_");
    }
}
