package in.maitraautomobiles.store;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingItem;
import in.maitraautomobiles.store.booking.BookingStatus;
import in.maitraautomobiles.store.booking.PayMethod;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.vehicle.Vehicle;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

/** Made-up settings, people, vehicles and bookings that the unit tests share. */
public final class Samples {
    public static final String SECRET = "unit-test-secret-unit-test-secret-1234";
    public static final OffsetDateTime NOON = OffsetDateTime.parse("2026-12-31T12:00:00+05:30");

    private Samples() {}

    /** Settings that a test can change one by one before it calls build. */
    public static final class Settings {
        public String secret = SECRET;
        public List<String> adminEmails = List.of(" Boss@Example.com ", "");
        public String adminPhone = "9000000001";
        public String adminPhoneAlias = "";
        public String fixedCode = "";
        public String googleId = "";
        public String paymentMode = "razorpay";
        public String keyId = "rzp_test_x";
        public String keySecret = "key-secret";
        public String webhookSecret = "hook-secret";
        public String mailMode = "log";
        public String resendKey = "";
        public String gmailAddress = "";
        public String gmailPassword = "";
        public Duration retryWait = Duration.ofMinutes(5);
        public String smsMode = "log";

        /** Makes the settings as Spring would read them. */
        public AppProperties build() {
            return new AppProperties("https://store.example", secret, adminEmails, adminPhone, adminPhoneAlias, false, 5,
                    new AppProperties.Login(fixedCode, 60, 5),
                    new AppProperties.Business("Maitra Automobiles", "", "", ""),
                    new AppProperties.Google(googleId, googleId),
                    new AppProperties.Payments(paymentMode, keyId, keySecret, webhookSecret, "https://pay.example"),
                    new AppProperties.Mail(mailMode, resendKey, "Store <no-reply@example.com>", gmailAddress, gmailPassword,
                            "smtps://smtp.example:465", retryWait),
                    new AppProperties.Sms(smsMode));
        }
    }

    /** Gives settings that suit most tests. Calls Settings.build. */
    public static AppProperties settings() {
        return new Settings().build();
    }

    /** Gives a customer who has both contacts. */
    public static AppUser customer(long id) {
        return new AppUser(id, "asha@example.com", "+919876543210", "Asha", "CUSTOMER");
    }

    /** Gives an admin who has both contacts. */
    public static AppUser admin() {
        return new AppUser(1, "boss@example.com", "+919000000001", "Boss", "ADMIN");
    }

    /** Gives a scooter of 1,05,000 rupees with a deposit of 5,000. */
    public static Vehicle vehicle(long id, int stock) {
        return new Vehicle(id, "S1 X", "Ola", "", "SCOOTER", 2026, 0, "Red", "", 105000, 5000, stock, List.of(), 242, 125,
                new BigDecimal("4"), null);
    }

    /** Gives the same scooter as part of a booking. */
    public static BookingItem item(long vehicleId) {
        return new BookingItem(vehicleId, "Ola S1 X", 105000, 5000);
    }

    /** Starts an unpaid booking of customer 7 that holds its vehicle. */
    public static BookingBuilder booking() {
        return new BookingBuilder();
    }

    /** A booking that a test can change one by one before it calls build. */
    public static final class BookingBuilder {
        public Long userId = 7L;
        public String email = "asha@example.com";
        public String phone = "9876543210";
        public boolean atStore;
        public long online = 5000;
        public BookingStatus status = BookingStatus.PENDING_PAYMENT;
        public String orderId;
        public boolean stockHeld = true;
        public OffsetDateTime holdExpiresAt;
        public String attention;
        public OffsetDateTime paidAt;
        public String payToken;
        public PayMethod payMethod;

        /** Makes it a paid booking. */
        public BookingBuilder paid() {
            status = BookingStatus.CONFIRMED;
            paidAt = NOON;
            return this;
        }

        /** Makes it one that an admin made for a customer without an account. */
        public BookingBuilder request() {
            userId = null;
            atStore = true;
            payToken = "qr-token";
            payMethod = PayMethod.UPI;
            return this;
        }

        /** Makes the booking. */
        public Booking build() {
            return new Booking(3, "MA26-1001", userId, email, "Asha", phone, atStore, atStore ? null : "1 MG Road",
                    atStore ? null : "Pune", atStore ? null : "Maharashtra", atStore ? null : "411001", status, 105000, online,
                    orderId, stockHeld, holdExpiresAt, attention, NOON, paidAt, payToken, payToken == null ? null : "link-token", payMethod);
        }
    }
}
