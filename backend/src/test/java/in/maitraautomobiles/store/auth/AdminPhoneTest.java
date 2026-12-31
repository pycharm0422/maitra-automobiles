package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.StoreSettings;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdminPhoneTest {
    private final StoreSettings stored = mock(StoreSettings.class);
    private AdminPhone phone;

    @BeforeEach
    void madeUpNumberWithAnAlias() {
        var s = new Samples.Settings();
        s.adminPhone = "111111111";
        s.adminPhoneAlias = "1111111111";
        phone = new AdminPhone(stored, s.build());
        when(stored.find("admin-phone")).thenReturn(Optional.empty());
    }

    @Test
    void theNumberComesFromTheSettingsUntilAnAdminChangesIt() {
        assertThat(phone.current()).isEqualTo("+91111111111");
        phone.change("+919876543210");
        verify(stored).save("admin-phone", "+919876543210");
        when(stored.find("admin-phone")).thenReturn(Optional.of("+919876543210"));
        assertThat(phone.current()).isEqualTo("+919876543210");
    }

    @Test
    void onlyTheAliasIsReplaced() {
        assertThat(phone.withoutAlias("+911111111111")).isEqualTo("+91111111111");
        assertThat(phone.withoutAlias("+919876543210")).isEqualTo("+919876543210");
    }

    @Test
    void madeUpNumbersAreAllowedOnlyWhenTheyAreTheAdmins() {
        assertThat(phone.allows("+91111111111")).isTrue();
        assertThat(phone.allows("+91222222222")).isFalse();
        var s = new Samples.Settings();
        s.adminPhone = "";
        assertThat(new AdminPhone(stored, s.build()).allows("")).isFalse();
    }
}
