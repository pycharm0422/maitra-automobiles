package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class LinkLoginTest {
    private static final Contact EMAIL = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private final ContactReader contacts = mock(ContactReader.class);
    private final LoginCodeService codes = mock(LoginCodeService.class);
    private final CustomerAccounts customers = mock(CustomerAccounts.class);
    private final AccountService accounts = mock(AccountService.class);
    private final SessionOpener sessions = mock(SessionOpener.class);
    private final LinkLogin login = new LinkLogin(contacts, codes, customers, accounts, sessions);

    @BeforeEach
    void readsTheEmail() {
        when(contacts.read("asha@example.com")).thenReturn(EMAIL);
    }

    /** Opens the link that was sent to Asha's email. */
    private AppUser open(String code) {
        return login.signIn("asha@example.com", code, "Asha", "9876543210", "asha@example.com");
    }

    @Test
    void theCodeIsCheckedBeforeAnAccountIsOpened() {
        when(accounts.signIn(EMAIL, "Asha")).thenReturn(Samples.customer(7));
        assertThat(open("123456").id()).isEqualTo(7);
        var order = inOrder(customers, codes, accounts);
        order.verify(customers).checkNotAdmin("9876543210", "asha@example.com");
        order.verify(codes).verify(EMAIL, "123456");
        order.verify(customers).registerIfNew("Asha", "9876543210", "asha@example.com");
        order.verify(accounts).signIn(EMAIL, "Asha");
    }

    @Test
    void aWrongCodeOpensNothing() {
        doThrow(ApiException.badRequest("no")).when(codes).verify(any(), any());
        assertThatThrownBy(() -> open("000000")).hasMessage("no");
        verifyNoInteractions(accounts, sessions);
    }

    @Test
    void adminsMustLogInThemselves() {
        when(accounts.signIn(EMAIL, "Asha")).thenReturn(Samples.admin());
        assertThatThrownBy(() -> open("123456")).hasMessageContaining("admin's account");
        verifyNoInteractions(sessions);
    }

    @Test
    void aLinkForAContactThatTheBookingLacksIsRefused() {
        assertThatThrownBy(() -> login.signIn(null, "123456", "Asha", "9876543210", null)).hasMessageContaining("not complete");
    }

    @Test
    void aNewCodeIsForTheContactAsTheStoreWritesIt() {
        when(codes.issue(EMAIL)).thenReturn("123456");
        assertThat(login.newCode("asha@example.com")).isEqualTo("123456");
    }
}
