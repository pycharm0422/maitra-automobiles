package in.maitraautomobiles.store.booking;

import static in.maitraautomobiles.store.booking.BookingStatus.CANCELLED;
import static in.maitraautomobiles.store.booking.BookingStatus.CONFIRMED;
import static in.maitraautomobiles.store.booking.BookingStatus.DELIVERED;
import static in.maitraautomobiles.store.booking.BookingStatus.EXPIRED;
import static in.maitraautomobiles.store.booking.BookingStatus.PENDING_PAYMENT;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BookingRulesTest {
    @Test
    void onlyPaidOpenBookingsMoveAndCancellingIsFinal() {
        assertThat(CONFIRMED.canChangeTo(DELIVERED)).isTrue();
        assertThat(DELIVERED.canChangeTo(CANCELLED)).isTrue();
        assertThat(CANCELLED.canChangeTo(CONFIRMED)).isFalse();
        assertThat(PENDING_PAYMENT.canChangeTo(CONFIRMED)).isFalse();
        assertThat(CONFIRMED.canChangeTo(EXPIRED)).isFalse();
    }

    @Test
    void exportedTextCannotRunAsASpreadsheetFormula() {
        assertThat(BookingCsv.cell("=HYPERLINK(\"x\")")).isEqualTo("\"'=HYPERLINK(\"\"x\"\")\"");
        assertThat(BookingCsv.cell(-5L)).isEqualTo("\"-5\"");
        assertThat(BookingCsv.cell("Pune")).isEqualTo("\"Pune\"");
    }
}
