package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.Phone;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Opens accounts for people who paid at the showroom or through a link that an admin sent them. */
@Service
public class CustomerAccounts {
    private final UserRepository users;
    private final AdminPhone adminPhone;
    private final AppProperties props;

    CustomerAccounts(UserRepository users, AdminPhone adminPhone, AppProperties props) {
        this.users = users;
        this.adminPhone = adminPhone;
        this.props = props;
    }

    /**
     * An account with an admin's contact in it would become an admin at its first login, so a customer cannot have
     * one. Calls Phone.normalise, AdminPhone.current and tidy.
     */
    public void checkNotAdmin(String phone, String email) {
        if (Phone.normalise(phone).equals(adminPhone.current()) || (email != null && props.adminEmails().contains(tidy(email)))) {
            throw ApiException.badRequest("This is an admin's number or email. Enter the customer's own.");
        }
    }

    /**
     * Finds the customer's account by the number, then by the email, or opens one with both. An account that exists is not
     * changed, because nobody has proven that the other contact belongs to the same person.
     * Calls Phone.normalise, tidy, UserRepository.findId and UserRepository.addIfNew.
     */
    @Transactional
    public long register(String name, String phone, String email) {
        String number = Phone.normalise(phone);
        String address = email == null ? null : tidy(email);
        return users.findId(number, address).orElseGet(() -> {
            users.addIfNew(name, number, address);
            return users.findId(number, address).orElseThrow();
        });
    }

    /** Opens an account with both contacts when neither has one yet. Calls UserRepository.findId and then addIfNew. */
    void registerIfNew(String name, String phone, String email) {
        String number = Phone.normalise(phone);
        String address = email == null ? null : tidy(email);
        if (users.findId(number, address).isEmpty()) {
            users.addIfNew(name, number, address);
        }
    }

    /** Writes an email the one way that the store uses, without spaces and in small letters. */
    private static String tidy(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
