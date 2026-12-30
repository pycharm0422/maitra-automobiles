package in.maitraautomobiles.store.auth;

import java.io.Serializable;

/** The logged-in person, kept in the session. */
public record AppUser(long id, String email, String name, String role) implements Serializable {
    public boolean admin() {
        return role.equals("ADMIN");
    }
}
