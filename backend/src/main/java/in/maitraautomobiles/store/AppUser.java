package in.maitraautomobiles.store;

import java.io.Serializable;

/** The logged-in person, kept in the session. */
public record AppUser(long id, String email, String name, String role) implements Serializable {
    boolean admin() {
        return role.equals("ADMIN");
    }
}
