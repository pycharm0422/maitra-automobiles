package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CustomerAccountsTest {
    private final UserRepository users = mock(UserRepository.class);
    private final AdminPhone adminPhone = mock(AdminPhone.class);
    private final CustomerAccounts customers = new CustomerAccounts(users, adminPhone, Samples.settings());

    @BeforeEach
    void oneAdminNumber() {
        when(adminPhone.current()).thenReturn("+919000000001");
    }

    @Test
    void anAdminsContactIsNeverACustomers() {
        assertThatThrownBy(() -> customers.checkNotAdmin("90000 00001", null)).hasMessageContaining("admin's number or email");
        assertThatThrownBy(() -> customers.checkNotAdmin("9876543210", " BOSS@example.com ")).hasMessageContaining("admin's number or email");
        assertThatCode(() -> customers.checkNotAdmin("9876543210", null)).doesNotThrowAnyException();
    }

    @Test
    void aKnownCustomerIsFoundAndNotChanged() {
        when(users.findId("+919876543210", "asha@example.com")).thenReturn(Optional.of(7L));
        assertThat(customers.register("Asha", "9876543210", " Asha@Example.com ")).isEqualTo(7);
        customers.registerIfNew("Asha", "9876543210", "asha@example.com");
        verify(users, never()).addIfNew(any(), any(), any());
    }

    @Test
    void someoneNewGetsAnAccountWithBothContacts() {
        when(users.findId("+919876543210", null)).thenReturn(Optional.empty(), Optional.of(8L));
        assertThat(customers.register("Asha", "9876543210", null)).isEqualTo(8);
        verify(users).addIfNew("Asha", "+919876543210", null);
    }
}
