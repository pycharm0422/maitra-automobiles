package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.SecretBox;
import in.maitraautomobiles.store.common.StoreSettings;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GmailSettingsTest {
    private final StoreSettings stored = mock(StoreSettings.class);
    private final SecretBox box = mock(SecretBox.class);

    @BeforeEach
    void nothingStored() {
        when(stored.find(anyString())).thenReturn(Optional.empty());
        when(box.lock("abcd")).thenReturn("LOCKED");
        when(box.open("LOCKED")).thenReturn(Optional.of("abcd"));
    }

    /** Makes the component with this account in the server's settings. */
    private GmailSettings with(String address, String password) {
        var s = new Samples.Settings();
        s.gmailAddress = address;
        s.gmailPassword = password;
        return new GmailSettings(stored, box, s.build());
    }

    /** Pretends that an admin entered an account. */
    private void enteredInDashboard() {
        when(stored.find("gmail-address")).thenReturn(Optional.of("dashboard@gmail.com"));
        when(stored.find("gmail-app-password")).thenReturn(Optional.of("LOCKED"));
    }

    @Test
    void theDashboardComesBeforeTheServerSettings() {
        assertThat(with("", "").current()).isEmpty();
        assertThat(with("server@gmail.com", "").current()).isEmpty();
        assertThat(with("server@gmail.com", "efgh").current()).contains(new GmailAccount("server@gmail.com", "efgh"));
        enteredInDashboard();
        assertThat(with("server@gmail.com", "efgh").current()).contains(new GmailAccount("dashboard@gmail.com", "abcd"));
    }

    @Test
    void aPasswordThatCannotBeOpenedCountsAsNone() {
        enteredInDashboard();
        when(box.open("LOCKED")).thenReturn(Optional.empty());
        assertThat(with("", "").current()).isEmpty();
    }

    @Test
    void thePasswordIsStoredLockedAndBothAreRemovedTogether() {
        GmailSettings settings = with("", "");
        settings.save(new GmailAccount("store@gmail.com", "ab cd"));
        verify(stored).save("gmail-address", "store@gmail.com");
        verify(stored).save(eq("gmail-app-password"), argThat("LOCKED"::equals));
        settings.remove();
        verify(stored).remove("gmail-address");
        verify(stored).remove("gmail-app-password");
    }
}
