package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AccountServiceTest {
    private static final Contact ASHA = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private static final Contact NEW_NUMBER = new Contact(Contact.Kind.MOBILE, "+919811111111");
    private final UserRepository users = mock(UserRepository.class);
    private final AdminPhone adminPhone = mock(AdminPhone.class);
    private final AccountService accounts = new AccountService(users, adminPhone, Samples.settings());

    @BeforeEach
    void oneAdminNumber() {
        when(adminPhone.current()).thenReturn("+919000000001");
        when(users.setContact(anyLong(), any())).thenReturn(true);
        when(users.findByPhone(any())).thenReturn(Optional.empty());
    }

    /** Puts this account in the pretend database. */
    private AppUser stored(long id, String email, String phone, String role) {
        var user = new AppUser(id, email, phone, "Asha", role);
        when(users.get(id)).thenReturn(user);
        when(users.save(any(), any())).thenReturn(user);
        return user;
    }

    @Test
    void aCustomerKeepsTheirRoleAndTheirNameIsTidied() {
        stored(7, "asha@example.com", null, "CUSTOMER");
        accounts.signIn(ASHA, "  Asha ");
        verify(users).save(ASHA, "Asha");
        accounts.signIn(ASHA, " ");
        verify(users).save(ASHA, null);
        verify(users, never()).setRole(anyLong(), any());
    }

    @Test
    void anAdminEmailOrTheAdminNumberMakesAnAdmin() {
        stored(1, "boss@example.com", null, "CUSTOMER");
        accounts.signIn(new Contact(Contact.Kind.EMAIL, "boss@example.com"), null);
        verify(users).setRole(1, "ADMIN");
        stored(2, null, "+919000000001", "CUSTOMER");
        accounts.signIn(new Contact(Contact.Kind.MOBILE, "+919000000001"), null);
        verify(users).setRole(2, "ADMIN");
    }

    @Test
    void someoneWhoIsNoLongerAnAdminLosesTheRole() {
        stored(3, "old-boss@example.com", null, "ADMIN");
        accounts.signIn(new Contact(Contact.Kind.EMAIL, "old-boss@example.com"), null);
        verify(users).setRole(3, "CUSTOMER");
    }

    @Test
    void aContactOfAnotherAccountIsRefused() {
        stored(7, "asha@example.com", null, "CUSTOMER");
        when(users.setContact(7, NEW_NUMBER)).thenReturn(false);
        assertThatThrownBy(() -> accounts.addContact(7, NEW_NUMBER)).hasMessageContaining("Another account already uses");
    }

    @Test
    void aContactThatTheAccountHasAlreadyChangesNothing() {
        AppUser boss = stored(1, "asha@example.com", "+919000000001", "ADMIN");
        assertThat(accounts.addContact(1, ASHA)).isEqualTo(boss);
        assertThat(accounts.addContact(1, new Contact(Contact.Kind.MOBILE, "+919000000001"))).isEqualTo(boss);
        verify(users, never()).setContact(anyLong(), any());
    }

    @Test
    void theAdminNumberCannotBeReplacedUnderMyAccount() {
        stored(1, null, "+919000000001", "ADMIN");
        assertThatThrownBy(() -> accounts.addContact(1, NEW_NUMBER)).hasMessageContaining("admin number");
        assertThat(accounts.addContact(1, ASHA)).isNotNull();
    }

    @Test
    void changingTheAdminNumberMovesTheAdminAccountUnlessTheNumberHasOne() {
        AppUser boss = stored(1, null, "+919000000001", "ADMIN");
        when(users.findByPhone("+919000000001")).thenReturn(Optional.of(boss));
        accounts.changeAdminPhone(NEW_NUMBER);
        verify(adminPhone).change("+919811111111");
        verify(users).setContact(1, NEW_NUMBER);

        AppUser asha = stored(7, null, "+919811111111", "CUSTOMER");
        when(users.findByPhone("+919811111111")).thenReturn(Optional.of(asha));
        when(adminPhone.current()).thenReturn("+919000000001", "+919811111111");
        accounts.changeAdminPhone(NEW_NUMBER);
        verify(users).setRole(1, "CUSTOMER");
        verify(users).setRole(7, "ADMIN");
        verify(users).setContact(1, NEW_NUMBER);
    }

    @Test
    void theAdminContactMustBeANumber() {
        assertThatThrownBy(() -> accounts.changeAdminPhone(ASHA)).hasMessageContaining("mobile number");
        verify(adminPhone, never()).change(any());
    }

    @Test
    void renamingTidiesTheName() {
        stored(7, "asha@example.com", null, "CUSTOMER");
        accounts.rename(7, " Asha K ");
        verify(users).setName(7, "Asha K");
    }
}
