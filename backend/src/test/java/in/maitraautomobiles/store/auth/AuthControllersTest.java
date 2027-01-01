package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** AuthController, AccountController and AdminSettingsController, with every helper replaced by a stand-in. */
class AuthControllersTest {
    private static final Contact EMAIL = new Contact(Contact.Kind.EMAIL, "asha@example.com");
    private static final Contact MOBILE = new Contact(Contact.Kind.MOBILE, "+919876543210");
    private final ContactReader contacts = mock(ContactReader.class);
    private final LoginCodeService codes = mock(LoginCodeService.class);
    private final PasswordService passwords = mock(PasswordService.class);
    private final AccountService accounts = mock(AccountService.class);
    private final SessionOpener sessions = mock(SessionOpener.class);
    private final LoginWays ways = mock(LoginWays.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AdminPhone adminPhone = mock(AdminPhone.class);
    private final AuthController auth = new AuthController(contacts, codes, passwords, accounts, sessions, ways);
    private final AccountController account = new AccountController(contacts, codes, accounts, users, sessions);
    private final AdminSettingsController settings = new AdminSettingsController(adminPhone, contacts, codes, accounts, ways, users);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @BeforeEach
    void readsBothContacts() {
        when(contacts.read("e")).thenReturn(EMAIL);
        when(contacts.read("m")).thenReturn(MOBILE);
        when(accounts.signIn(any(), any())).thenReturn(Samples.customer(7));
    }

    @Test
    void aVisitorGetsACodeOnlyForAnAllowedWayButALoggedInPersonForAny() {
        doThrow(ApiException.badRequest("not this way")).when(ways).check(MOBILE);
        assertThatThrownBy(() -> auth.sendCode(new AuthController.ContactInput("m"), null, request)).hasMessage("not this way");
        verifyNoInteractions(codes);
        auth.sendCode(new AuthController.ContactInput("m"), Samples.customer(7), request);
        verify(codes).send(MOBILE, "127.0.0.1");
    }

    @Test
    void aRightCodeLogsInAndCanSetAPassword() {
        auth.verify(new AuthController.CodeInput("e", "123456", "Asha", "green mango"), null, request, response);
        var order = inOrder(passwords, codes, accounts, sessions);
        order.verify(passwords).checkUsable("green mango");
        order.verify(codes).verify(EMAIL, "123456");
        order.verify(accounts).signIn(EMAIL, "Asha");
        order.verify(passwords).set(7, "green mango");
        order.verify(sessions).open(Samples.customer(7), request, response);
    }

    @Test
    void someoneLoggedInKeepsTheirAccountWhenTheyChooseAPassword() {
        when(accounts.addContact(8, EMAIL)).thenReturn(Samples.customer(8));
        auth.verify(new AuthController.CodeInput("e", "123456", null, "green mango"), Samples.customer(8), request, response);
        verify(codes).verify(EMAIL, "123456");
        verify(passwords).set(8, "green mango");
        verify(sessions).open(Samples.customer(8), request, response);
        verify(accounts, never()).signIn(any(), any());
    }

    @Test
    void noPasswordIsSetWhenTheContactBelongsToAnotherAccount() {
        doThrow(ApiException.conflict("taken")).when(accounts).addContact(8, EMAIL);
        assertThatThrownBy(() -> auth.verify(new AuthController.CodeInput("e", "123456", null, "green mango"), Samples.customer(8), request, response))
                .hasMessage("taken");
        verify(passwords, never()).set(anyLong(), any());
        verifyNoInteractions(sessions);
    }

    @Test
    void aWrongCodeOrPasswordNeverOpensASession() {
        doThrow(ApiException.badRequest("no")).when(codes).verify(any(), any());
        assertThatThrownBy(() -> auth.verify(new AuthController.CodeInput("e", "000000", null, null), null, request, response)).hasMessage("no");
        doThrow(ApiException.badRequest("no")).when(passwords).verify(any(), any(), any());
        assertThatThrownBy(() -> auth.password(new AuthController.PasswordInput("e", "x"), request, response)).hasMessage("no");
        verifyNoInteractions(accounts, sessions);
    }

    @Test
    void aRightPasswordLogsIn() {
        auth.password(new AuthController.PasswordInput("e", "green mango"), request, response);
        verify(sessions).open(Samples.customer(7), request, response);
    }

    @Test
    void meIsEmptyForAVisitorAndFreshForAPerson() {
        assertThat(account.me(null).getStatusCode().value()).isEqualTo(204);
        when(users.get(7)).thenReturn(new AppUser(7, null, "+919876543210", null, "ADMIN"));
        when(users.isFirstLogin(7)).thenReturn(true);
        assertThat(account.me(Samples.customer(7)).getBody())
                .isEqualTo(new AccountController.Me(null, "+919876543210", "", true, false, true));
    }

    @Test
    void aChangedNameOrContactRenewsTheSession() {
        var renamed = new AppUser(7, "asha@example.com", null, "Asha K", "CUSTOMER");
        when(accounts.rename(7, "Asha K")).thenReturn(renamed);
        when(accounts.addContact(7, MOBILE)).thenReturn(Samples.customer(7));
        assertThat(account.rename(new AccountController.NameInput("Asha K"), Samples.customer(7), request, response).name()).isEqualTo("Asha K");
        verify(sessions).open(renamed, request, response);
        account.addContact(new ContactCode("m", "123456"), Samples.customer(7), request, response);
        verify(codes).verify(MOBILE, "123456");
        verify(sessions).open(Samples.customer(7), request, response);
    }

    @Test
    void aContactIsNotAddedWithoutItsCode() {
        doThrow(ApiException.badRequest("no")).when(codes).verify(any(), any());
        assertThatThrownBy(() -> account.addContact(new ContactCode("m", "000000"), Samples.customer(7), request, response)).hasMessage("no");
        verify(accounts, never()).addContact(anyLong(), any());
    }

    @Test
    void theAdminNumberChangesOnlyToAProvenMobileNumber() {
        assertThatThrownBy(() -> settings.changeAdminPhone(new ContactCode("e", "123456"))).hasMessageContaining("mobile number");
        verifyNoInteractions(codes);
        when(adminPhone.current()).thenReturn("+919876543210");
        assertThat(settings.changeAdminPhone(new ContactCode("m", "123456")).adminPhone()).isEqualTo("+919876543210");
        var order = inOrder(codes, accounts);
        order.verify(codes).verify(MOBILE, "123456");
        order.verify(accounts).changeAdminPhone(MOBILE);
    }

    @Test
    void theLoginChoiceIsCheckedAgainstTheAccountAsItIsNow() {
        when(users.get(1)).thenReturn(Samples.admin());
        when(ways.choice()).thenReturn(LoginWays.Choice.EMAIL);
        assertThat(settings.changeLoginWays(new AdminSettingsController.WaysInput(LoginWays.Choice.EMAIL), Samples.admin()).loginWays())
                .isEqualTo(LoginWays.Choice.EMAIL);
        verify(ways).change(LoginWays.Choice.EMAIL, Samples.admin());
    }
}
