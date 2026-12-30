package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.AppProperties;
import java.util.Locale;
import org.springframework.stereotype.Service;

/** Finds or creates the account for an email that has been proven to belong to the visitor. */
@Service
class AccountService {
    private final UserRepository users;
    private final AppProperties props;

    AccountService(UserRepository users, AppProperties props) {
        this.users = users;
        this.props = props;
    }

    AppUser signIn(String verifiedEmail, String name) {
        String email = normalise(verifiedEmail);
        return users.save(email, name, props.adminEmails().contains(email) ? "ADMIN" : "CUSTOMER");
    }

    static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
