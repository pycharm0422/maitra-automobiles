package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.maitraautomobiles.store.Samples;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;

class AppPropertiesTest {
    /** Makes settings with one change. */
    private static AppProperties with(Consumer<Samples.Settings> change) {
        var s = new Samples.Settings();
        change.accept(s);
        return s.build();
    }

    @Test
    void theStoreDoesNotStartWithAWeakSecretOrAnUnknownMode() {
        assertThatThrownBy(() -> with(s -> s.secret = null)).hasMessageContaining("APP_SECRET");
        assertThatThrownBy(() -> with(s -> s.secret = "x".repeat(31))).hasMessageContaining("APP_SECRET");
        assertThatThrownBy(() -> with(s -> s.paymentMode = "cash")).hasMessageContaining("PAYMENTS_MODE");
        assertThatThrownBy(() -> with(s -> s.mailMode = "post")).hasMessageContaining("MAIL_MODE");
        assertThatThrownBy(() -> with(s -> s.smsMode = "pigeon")).hasMessageContaining("SMS_MODE");
    }

    @Test
    void adminsAreWrittenTheWayThatTheStoreStoresThem() {
        assertThat(Samples.settings().adminEmails()).containsExactly("boss@example.com");
        assertThat(Samples.settings().adminPhone()).isEqualTo("+919000000001");
        assertThat(with(s -> { s.adminEmails = null; s.adminPhone = " "; })).satisfies(p -> {
            assertThat(p.adminEmails()).isEmpty();
            assertThat(p.adminPhone()).isEmpty();
        });
    }

    @Test
    void autoChoosesRazorpayOnceThereIsAKey() {
        assertThat(with(s -> { s.paymentMode = "auto"; s.keyId = " "; }).payments().demo()).isTrue();
        assertThat(with(s -> { s.paymentMode = "auto"; s.keyId = " rzp_test_y "; }).payments()).satisfies(p -> {
            assertThat(p.mode()).isEqualTo("razorpay");
            assertThat(p.keyId()).isEqualTo("rzp_test_y");
        });
    }

    @Test
    void customersCanPayOnlyWhenBothKeysAreThere() {
        assertThat(Samples.settings().payments().ready()).isTrue();
        assertThat(with(s -> s.keySecret = "").payments().ready()).isFalse();
        assertThat(with(s -> { s.paymentMode = "demo"; s.keyId = ""; s.keySecret = ""; }).payments().ready()).isTrue();
    }

    @Test
    void googleAndSmsAreOffUntilTheyAreSetUp() {
        assertThat(Samples.settings().google().enabled()).isFalse();
        assertThat(with(s -> s.googleId = "id").google().enabled()).isTrue();
        assertThat(with(s -> s.smsMode = "none").sms().enabled()).isFalse();
    }
}
