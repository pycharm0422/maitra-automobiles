package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** Starting a session, coming back from Google, and the check on every dashboard request. */
class SessionsTest {
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void theSessionGetsANewIdAndHoldsThePersonWithTheirRole() {
        String before = request.getSession().getId();
        new SessionOpener().open(Samples.admin(), request, response);
        assertThat(request.getSession().getId()).isNotEqualTo(before);
        var saved = (SecurityContext) request.getSession().getAttribute("SPRING_SECURITY_CONTEXT");
        assertThat(saved.getAuthentication().getPrincipal()).isEqualTo(Samples.admin());
        assertThat(saved.getAuthentication().getAuthorities()).extracting(Object::toString).contains("ROLE_ADMIN");
    }

    @Test
    void theSessionNameFitsItsColumnWhateverThePersonIsCalled() {
        assertThat(new AppUser(7, "a".repeat(200) + "@example.com", null, "n".repeat(120), "CUSTOMER").getName()).isEqualTo("7");
        assertThat(Samples.admin().admin()).isTrue();
        assertThat(Samples.customer(7).admin()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"true,true,/login/done", "false,true,/login?error=google", "true,false,/login?error=google", "true,,/login?error=google"})
    void googleOpensTheStoreOnlyForACheckedEmailWhileEmailLoginIsOn(boolean emailOn, Boolean verified, String goesTo) throws Exception {
        var contacts = mock(ContactReader.class);
        var accounts = mock(AccountService.class);
        var sessions = mock(SessionOpener.class);
        var ways = mock(LoginWays.class);
        var person = mock(OidcUser.class);
        when(ways.email()).thenReturn(emailOn);
        when(person.getEmailVerified()).thenReturn(verified);
        new GoogleLoginHandler(contacts, accounts, sessions, ways)
                .onAuthenticationSuccess(request, response, new TestingAuthenticationToken(person, null));
        assertThat(response.getRedirectedUrl()).isEqualTo(goesTo);
        if (goesTo.contains("error")) {
            verifyNoInteractions(accounts, sessions);
        }
    }

    @Test
    void theDashboardAsksTheDatabaseEachTime() {
        var users = mock(UserRepository.class);
        var access = new AdminAccess(users);
        var admin = new TestingAuthenticationToken(Samples.admin(), null);
        when(users.isAdmin(1)).thenReturn(true, false);
        assertThat(access.authorize(() -> admin, null).isGranted()).isTrue();
        assertThat(access.authorize(() -> admin, null).isGranted()).isFalse();
        assertThat(access.authorize(() -> null, null).isGranted()).isFalse();
        assertThat(access.authorize(() -> new TestingAuthenticationToken("anonymousUser", null), null).isGranted()).isFalse();
    }
}
