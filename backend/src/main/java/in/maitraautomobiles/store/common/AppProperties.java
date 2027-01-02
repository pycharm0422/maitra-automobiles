package in.maitraautomobiles.store.common;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String baseUrl, String secret, List<String> adminEmails, String adminPhone, String adminPhoneAlias, boolean seedSamples,
                            int enquiriesPerHour, Login login, Business business, Google google, Payments payments,
                            Mail mail, Sms sms) {

    public AppProperties {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("Set APP_SECRET to a random text of at least 32 characters");
        }
        if (!List.of("razorpay", "demo").contains(payments.mode())) {
            throw new IllegalStateException("PAYMENTS_MODE must be razorpay, demo or auto");
        }
        if (!List.of("resend", "log").contains(mail.mode())) {
            throw new IllegalStateException("MAIL_MODE must be resend or log");
        }
        if (!List.of("none", "log").contains(sms.mode())) {
            throw new IllegalStateException("SMS_MODE must be none or log");
        }
        adminEmails = adminEmails == null ? List.of()
                : adminEmails.stream().map(e -> e.trim().toLowerCase()).filter(e -> !e.isEmpty()).toList();
        adminPhone = phone(adminPhone);
        adminPhoneAlias = phone(adminPhoneAlias);
    }

    /**
     * Writes a number from the settings the way that the store stores it. Empty when there is none. Calls
     * Phone.normalise.
     */
    private static String phone(String setting) {
        return setting == null || setting.isBlank() ? "" : Phone.normalise(setting);
    }

    public record Login(String fixedCode, int resendSeconds, int codesPerHour) {}

    public record Business(String name, String phone, String email, String address) {}

    public record Google(String clientId, String clientSecret) {
        /** Says whether Google login is set up. */
        public boolean enabled() {
            return !clientId.isBlank() && !clientSecret.isBlank();
        }
    }

    public record Payments(String mode, String keyId, String keySecret, String webhookSecret, String apiUrl) {
        public Payments {
            // Keys are pasted by hand, so spaces around them are ignored.
            keyId = keyId.strip();
            keySecret = keySecret.strip();
            webhookSecret = webhookSecret.strip();
            mode = choose(mode, keyId);
        }

        /** "auto" means Razorpay once there is a key, and the pretend payment screen until then. */
        public static String choose(String mode, String keyId) {
            return !mode.equals("auto") ? mode : keyId.isBlank() ? "demo" : "razorpay";
        }

        /** Says whether payments are pretend. */
        public boolean demo() {
            return mode.equals("demo");
        }
        /** Says whether customers can pay. Calls demo. */
        public boolean ready() {
            return demo() || (!keyId.isBlank() && !keySecret.isBlank());
        }
    }

    /**
     * The Gmail address and app password are optional. An admin can also enter them in the dashboard. With RabbitMQ, a
     * failed email waits this long before the next try.
     */
    public record Mail(String mode, String resendKey, String from, String gmailAddress, String gmailAppPassword, String gmailServer,
                       Duration retryWait) {}

    public record Sms(String mode) {
        /** Says whether text messages can be sent. */
        public boolean enabled() {
            return !mode.equals("none");
        }
    }
}
