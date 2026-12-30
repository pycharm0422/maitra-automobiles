package in.maitraautomobiles.store.common;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String baseUrl, String secret, List<String> adminEmails, boolean seedSamples,
                            Business business, Google google, Payments payments, Mail mail) {

    public AppProperties {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Set APP_SECRET to a random text of at least 32 characters");
        }
        if (!List.of("razorpay", "demo").contains(payments.mode())) {
            throw new IllegalStateException("PAYMENTS_MODE must be razorpay or demo");
        }
        if (!List.of("resend", "log").contains(mail.mode())) {
            throw new IllegalStateException("MAIL_MODE must be resend or log");
        }
        adminEmails = adminEmails == null ? List.of()
                : adminEmails.stream().map(e -> e.trim().toLowerCase()).filter(e -> !e.isEmpty()).toList();
    }

    public record Business(String name, String phone, String email, String address) {}

    public record Google(String clientId, String clientSecret) {
        public boolean enabled() {
            return !clientId.isBlank() && !clientSecret.isBlank();
        }
    }

    public record Payments(String mode, String keyId, String keySecret, String webhookSecret, String apiUrl) {
        public boolean demo() {
            return mode.equals("demo");
        }
        public boolean ready() {
            return demo() || (!keyId.isBlank() && !keySecret.isBlank());
        }
    }

    public record Mail(String mode, String resendKey, String from) {}
}
