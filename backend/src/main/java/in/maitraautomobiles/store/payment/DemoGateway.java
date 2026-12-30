package in.maitraautomobiles.store.payment;

import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** A pretend company for trying the store without an account. No money moves. */
@Component
@ConditionalOnProperty(name = "app.payments.mode", havingValue = "demo")
class DemoGateway implements PaymentGateway {
    DemoGateway() {
        LoggerFactory.getLogger(DemoGateway.class).warn("Payments are in DEMO mode. No real money is collected.");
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
}
