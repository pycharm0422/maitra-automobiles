package in.maitraautomobiles.store.payment;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class PaymentRepositoryTest extends DatabaseTest {
    @Autowired PaymentRepository payments;
    private long booking;

    @BeforeEach
    void aBooking() {
        booking = db.sql("""
                insert into bookings (number, user_id, customer_name, phone, at_store, price_total, deposit_total)
                values ('MA26-1', ?, 'Asha', '9876543210', true, 105000, 5000) returning id""").param(addUser("asha@example.com", null)).query(Long.class).single();
    }

    @Test
    void aPaymentIsNewOnlyOnceAndALaterReportFillsInTheMethod() {
        assertThat(payments.addSuccess(booking, "pay_1", 5000, null)).isTrue();
        assertThat(payments.addSuccess(booking, "pay_1", 5000, "upi")).isFalse();
        assertThat(payments.addSuccess(booking, "pay_1", 5000, "card")).isFalse();
        assertThat(payments.findAll()).singleElement().satisfies(p -> {
            assertThat(p.method()).isEqualTo("upi");
            assertThat(p.bookingNumber()).isEqualTo("MA26-1");
            assertThat(p.customerName()).isEqualTo("Asha");
        });
    }

    @Test
    void aPaymentCanFailFirstAndSucceedLater() {
        assertThat(payments.addFailure(booking, "pay_1", 5000, null, "Declined")).isTrue();
        assertThat(payments.addFailure(booking, "pay_1", 5000, null, "Declined again")).isFalse();
        assertThat(payments.addSuccess(booking, "pay_1", 5000, "upi")).isTrue();
        assertThat(payments.findAll()).extracting(p -> p.status() + " " + p.error()).containsExactly("SUCCESS null", "FAILED Declined");
    }
}
