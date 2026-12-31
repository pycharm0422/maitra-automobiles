package in.maitraautomobiles.store.auth;

import java.util.function.Supplier;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

/** Checks the database on every dashboard request, so an account that stops being an admin loses access at once. */
@Component
public class AdminAccess implements AuthorizationManager<RequestAuthorizationContext> {
    private final UserRepository users;

    AdminAccess(UserRepository users) {
        this.users = users;
    }

    /**
     * Decides whether this visitor may use an admin address. Spring Security asks it before each one. Calls
     * UserRepository.isAdmin.
     */
    @Override
    public AuthorizationDecision authorize(Supplier<? extends Authentication> visitor, RequestAuthorizationContext request) {
        Authentication who = visitor.get();
        return new AuthorizationDecision(who != null && who.getPrincipal() instanceof AppUser user && users.isAdmin(user.id()));
    }
}
