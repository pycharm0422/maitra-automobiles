package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.mail.EmailMessage;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookingEmailsTest {
    private final List<EmailMessage> sent = new ArrayList<>();
    private final BookingEmails emails = new BookingEmails(sent::add, Samples.settings());

    /** Announces this booking as confirmed. */
    private void confirmed(Booking b) {
        emails.on(new BookingConfirmed(b, List.of(Samples.item(22))));
    }

    /** Announces that the payment of this booking failed. */
    private void failed(Booking b) {
        emails.on(new PaymentFailed(b, List.of(Samples.item(22)), "Card declined"));
    }

    @Test
    void theCustomerAndTheAdminGetTheAmountsInIndianStyle() {
        confirmed(Samples.booking().paid().build());
        assertThat(sent).extracting(EmailMessage::to, EmailMessage::subject).containsExactly(
                tuple("asha@example.com", "Booking MA26-1001 is confirmed"),
                tuple("boss@example.com", "New booking MA26-1001"));
        assertThat(sent.getFirst().text()).contains("Ola S1 X, price ₹1,05,000", "Deposit paid: ₹5,000", "Balance due: ₹1,00,000",
                "about the balance and delivery", "https://store.example/bookings/MA26-1001");
        assertThat(sent.getLast().text()).contains("Asha, 9876543210", "1 MG Road, Pune, Maharashtra 411001");
    }

    @Test
    void aFullPaymentLeavesNoBalance() {
        var b = Samples.booking().paid();
        b.online = 105000;
        confirmed(b.build());
        assertThat(sent).allSatisfy(m -> assertThat(m.text()).contains("Paid in full: ₹1,05,000").doesNotContain("Balance", "Deposit", "balance"));
    }

    @Test
    void aBookingWithAProblemStandsOutForTheAdmin() {
        var b = Samples.booking().paid();
        b.email = null;
        b.attention = "Paid twice.";
        confirmed(b.build());
        assertThat(sent).singleElement().satisfies(m -> {
            assertThat(m.to()).isEqualTo("boss@example.com");
            assertThat(m.subject()).contains("needs attention");
            assertThat(m.text()).contains("Paid twice.");
        });
    }

    @Test
    void afterAFailedPaymentTheCustomerCanTryAgainAndTheAdminKnows() {
        var b = Samples.booking();
        b.holdExpiresAt = Samples.NOON;
        failed(b.build());
        assertThat(sent).extracting(EmailMessage::subject)
                .containsExactly("Payment for booking MA26-1001 failed", "Payment failed for booking MA26-1001");
        assertThat(sent.getFirst().text()).contains("not confirmed yet", "Amount: ₹5,000", "Reason: Card declined",
                "try again here: https://store.example/bookings/MA26-1001", "until 31 Dec, 12:00 PM.");
        assertThat(sent.getLast().text()).contains("Asha, 9876543210", "Reason: Card declined");
    }

    @Test
    void aCustomerOfAPaymentRequestNeedsANewLink() {
        failed(Samples.booking().request().build());
        assertThat(sent.getFirst().text()).contains("ask the store for a new payment link").doesNotContain("/bookings/", "We keep");
    }
}
