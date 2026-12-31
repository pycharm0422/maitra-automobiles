package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.Samples;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What the booking forms accept, and how a booking describes itself. */
class BookingFormsTest {
    private static final Validator VALIDATOR = Validation.buildDefaultValidatorFactory().getValidator();

    /** Gives the messages that the visitor would see. */
    private static List<String> problems(Object form) {
        return VALIDATOR.validate(form).stream().map(v -> v.getMessage()).sorted().toList();
    }

    @Test
    void aDeliveryNeedsTheWholeAddress() {
        assertThat(problems(new ContactDetails("Asha", "98765 43210", null, " 1 MG Road ", "Pune", "Maharashtra", "411001"))).isEmpty();
        assertThat(problems(new ContactDetails(" ", "123", false, " ", null, "", null))).containsExactly("Enter a 10-digit Indian mobile number that starts with 6, 7, 8 or 9.",
                "Enter your PIN code.", "Enter your address.", "Enter your city.", "Enter your name.", "Enter your state.");
        assertThat(problems(new ContactDetails("Asha", "9876543210", false, "1 MG Road", "Pune", "Maharashtra", "0411"))).containsExactly("Enter a 6-digit PIN code.");
    }

    @Test
    void collectingAtTheStoreDropsTheAddress() {
        var c = new ContactDetails("Asha", "9876543210", true, "1 MG Road", "Pune", "x", "bad");
        assertThat(problems(c)).isEmpty();
        assertThat(c.address()).isNull();
        assertThat(c.pincode()).isNull();
    }

    @Test
    void aPaymentRequestNeedsAPersonAVehicleAndAnAmount() {
        assertThat(problems(new RequestInput("Asha", "9876543210", "", 22L, 5000L, PayMethod.ANY))).isEmpty();
        assertThat(problems(new RequestInput("", "9876543210", "asha@", null, 0L, null))).containsExactly("Choose a vehicle.",
                "Choose how the customer will pay.", "Enter a valid email.", "Enter the amount.", "Enter the customer's name.");
    }

    @Test
    void aBookingKnowsItsBalanceAndWhereItGoes() {
        Booking b = Samples.booking().build();
        assertThat(b.balance()).isEqualTo(100000);
        assertThat(b.paid()).isFalse();
        assertThat(b.destination()).isEqualTo("1 MG Road, Pune, Maharashtra 411001");
        assertThat(Samples.booking().request().paid().build()).satisfies(r -> {
            assertThat(r.paid()).isTrue();
            assertThat(r.destination()).isEqualTo("Collects at the store");
        });
        assertThat(Channel.EMAIL.contact(b)).isEqualTo("asha@example.com");
        assertThat(Channel.WHATSAPP.contact(b)).isEqualTo("9876543210");
    }
}
