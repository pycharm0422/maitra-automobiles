package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.auth.LoginWays.Choice;
import in.maitraautomobiles.store.common.StoreSettings;
import in.maitraautomobiles.store.mail.EmailSender;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LoginWaysTest {
    private static final Contact EMAIL = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private static final Contact MOBILE = new Contact(Contact.Kind.MOBILE, "+919876543210");
    private final StoreSettings stored = mock(StoreSettings.class);
    private final EmailSender mail = mock(EmailSender.class);

    /** Makes the component after an admin chose this, or null when nobody has. */
    private LoginWays with(String choice, String smsMode) {
        when(stored.find("login-ways")).thenReturn(Optional.ofNullable(choice));
        var s = new Samples.Settings();
        s.smsMode = smsMode;
        return new LoginWays(stored, mail, s.build());
    }

    @Test
    void bothWaysAreOpenUntilAnAdminChooses() {
        assertThat(with(null, "log").choice()).isEqualTo(Choice.BOTH);
        with(null, "log").check(EMAIL);
        with(null, "log").check(MOBILE);
    }

    @Test
    void theOtherWayIsRefusedAfterAChoice() {
        assertThatThrownBy(() -> with("EMAIL", "log").check(MOBILE)).hasMessage("Please log in with your email.");
        assertThatThrownBy(() -> with("MOBILE", "log").check(EMAIL)).hasMessage("Please log in with your mobile number.");
    }

    @Test
    void emailStaysOpenWhileNoTextMessageCanBeSent() {
        LoginWays ways = with("MOBILE", "none");
        assertThat(ways.email()).isTrue();
        assertThat(ways.mobile()).isFalse();
    }

    @Test
    void aChoiceThatLocksTheAdminOutIsRefused() {
        var noPhone = new AppUser(1, "boss@example.com", null, "Boss", "ADMIN");
        var noEmail = new AppUser(1, null, "+919000000001", "Boss", "ADMIN");
        assertThatThrownBy(() -> with(null, "none").change(Choice.MOBILE, Samples.admin())).hasMessageContaining("SMS company");
        assertThatThrownBy(() -> with(null, "log").change(Choice.MOBILE, noPhone)).hasMessageContaining("Add your mobile number");
        assertThatThrownBy(() -> with(null, "log").change(Choice.EMAIL, Samples.admin())).hasMessageContaining("Gmail account");
        when(mail.ready()).thenReturn(true);
        assertThatThrownBy(() -> with(null, "log").change(Choice.EMAIL, noEmail)).hasMessageContaining("Add your email");
        verify(stored, never()).save(any(), any());
        with(null, "log").change(Choice.EMAIL, Samples.admin());
        verify(stored).save("login-ways", "EMAIL");
    }
}
