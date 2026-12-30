package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds, creates and changes accounts. Every contact given here must already be proven to belong to the visitor, by a
 * code, a password or Google. Saving an unproven one would let a stranger take over an account, or become an admin.
 */
@Service
@Transactional
class AccountService {
    private final UserRepository users;
    private final AppProperties props;

    AccountService(UserRepository users, AppProperties props) {
        this.users = users;
        this.props = props;
    }

    AppUser signIn(Contact proven, String name) {
        return withRole(users.save(proven, name == null || name.isBlank() ? null : name.trim()));
    }

    AppUser addContact(long userId, Contact proven) {
        if (!users.setContact(userId, proven)) {
            throw ApiException.conflict("Another account already uses " + proven.value() + ". Log in with it instead.");
        }
        return withRole(users.get(userId));
    }

    AppUser rename(long userId, String name) {
        users.setName(userId, name.trim());
        return users.get(userId);
    }

    /** Admins are listed in the settings by email. Checking at each login means a removed admin loses access. */
    private AppUser withRole(AppUser user) {
        String role = user.email() != null && props.adminEmails().contains(user.email()) ? "ADMIN" : "CUSTOMER";
        if (!role.equals(user.role())) {
            users.setRole(user.id(), role);
        }
        return users.get(user.id());
    }
}
