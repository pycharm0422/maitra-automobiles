package in.maitraautomobiles.store.auth;

import java.io.Serializable;

/** The logged-in person, kept in the session. The email or the phone can be null, but never both. */
public record AppUser(long id, String email, String phone, String name, String role) implements Serializable {
    public boolean admin() {
        return role.equals("ADMIN");
    }
}
