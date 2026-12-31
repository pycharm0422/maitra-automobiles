package in.maitraautomobiles.store.auth;

import java.io.Serializable;
import org.springframework.security.core.AuthenticatedPrincipal;

/** The logged-in person, kept in the session. The email or the phone can be null, but never both. */
public record AppUser(long id, String email, String phone, String name, String role)
        implements Serializable, AuthenticatedPrincipal {
    /** The session table stores this in 100 characters, so it must not be the whole record. */
    @Override
    public String getName() {
        return String.valueOf(id);
    }

    /** Says whether this person had the admin role when they logged in. */
    public boolean admin() {
        return role.equals("ADMIN");
    }
}
