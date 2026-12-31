package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.mail.EmailSender;
import java.util.List;
import org.junit.jupiter.api.Test;

class BookingEmailsTest {
    private final EmailSender email = mock(EmailSender.class);
    private final BookingEmails emails = new BookingEmails(email, Samples.settings());

    /** Announces this booking as confirmed. */
    private void confirmed(Booking b) {
        emails.on(new BookingConfirmed(b, List.of(Samples.item(22))));
    }

    @Test
    void theCustomerAndTheAdminGetTheAmountsInIndianStyle() {
        confirmed(Samples.booking().paid().build());
        verify(email).send(eq("asha@example.com"), eq("Booking MA26-1001 is confirmed"), argThat(t -> t.contains("Ola S1 X, price ₹1,05,000")
                && t.contains("Deposit paid: ₹5,000") && t.contains("Balance due: ₹1,00,000") && t.contains("https://store.example/bookings/MA26-1001")));
        verify(email).send(eq("boss@example.com"), eq("New booking MA26-1001"), contains("1 MG Road, Pune, Maharashtra 411001"));
    }

    @Test
    void aBookingWithAProblemStandsOutForTheAdmin() {
        var b = Samples.booking().paid();
        b.email = null;
        b.attention = "Paid twice.";
        confirmed(b.build());
        verify(email).send(eq("boss@example.com"), contains("needs attention"), contains("Paid twice."));
        verify(email, times(1)).send(any(), any(), any());
    }

    @Test
    void aFailedEmailStopsNeitherTheBookingNorTheNextEmail() {
        doThrow(new IllegalStateException("down")).when(email).send(any(), any(), any());
        assertThatCode(() -> confirmed(Samples.booking().paid().build())).doesNotThrowAnyException();
        verify(email).send(eq("boss@example.com"), any(), any());
    }
}
