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

    @Override
    public String mode() {
        return "demo";
    }

    @Override
    public String publicKey() {
        return "";
    }

    @Override
    public String createOrder(String bookingNumber, long rupees) {
        return "demo_" + UUID.randomUUID();
    }

    @Override
    public boolean made(String orderId) {
        return orderId.startsWith("demo_");
    }
}
