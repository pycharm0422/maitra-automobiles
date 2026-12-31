package in.maitraautomobiles.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** Turns a finished Google sign-in into the store's own session. */
@Component
public class GoogleLoginHandler implements AuthenticationSuccessHandler {
    public static final String FAILED = "/login?error=google";

    private final ContactReader contacts;
    private final AccountService accounts;
    private final SessionOpener sessions;
    private final LoginWays ways;

    GoogleLoginHandler(ContactReader contacts, AccountService accounts, SessionOpener sessions, LoginWays ways) {
        this.contacts = contacts;
        this.accounts = accounts;
        this.sessions = sessions;
        this.ways = ways;
    }

    /**
     * Logs in the person that Google has checked. Spring calls it when they come back from Google. Calls
     * LoginWays.email, ContactReader.read, AccountService.signIn and SessionOpener.open.
     */
    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        OidcUser person = (OidcUser) authentication.getPrincipal();
        if (!ways.email() || !Boolean.TRUE.equals(person.getEmailVerified())) {
            request.getSession().invalidate();
            response.sendRedirect(FAILED);
            return;
        }
        sessions.open(accounts.signIn(contacts.read(person.getEmail()), person.getFullName()), request, response);
        response.sendRedirect("/login/done");
    }
}
