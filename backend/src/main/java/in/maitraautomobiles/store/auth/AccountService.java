package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.Phone;
import java.util.Optional;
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
    private final AdminPhone adminPhone;
    private final AppProperties props;

    AccountService(UserRepository users, AdminPhone adminPhone, AppProperties props) {
        this.users = users;
        this.adminPhone = adminPhone;
        this.props = props;
    }

    /**
     * Finds the account of a proven contact, or opens one, and decides whether it is an admin. Calls
     * UserRepository.save and withRole.
     */
    AppUser signIn(Contact proven, String name) {
        return withRole(users.save(proven, name == null || name.isBlank() ? null : name.trim()));
    }

    /**
     * Puts a proven email or number in an account, unless it is there already. Refuses one that another account has.
     * Calls UserRepository.get, AdminPhone.current, UserRepository.setContact and withRole.
     */
    AppUser addContact(long userId, Contact proven) {
        AppUser user = users.get(userId);
        if (proven.value().equals(proven.kind() == Contact.Kind.EMAIL ? user.email() : user.phone())) {
            return withRole(user);
        }
        String oldPhone = user.phone();
        if (proven.kind() == Contact.Kind.MOBILE && oldPhone != null && oldPhone.equals(adminPhone.current())) {
            throw ApiException.badRequest("This is the admin number. Change it in Admin, under Settings.");
        }
        if (!users.setContact(userId, proven)) {
            throw ApiException.conflict("Another account already uses " + proven.value() + ". Log in with it instead.");
        }
        return withRole(users.get(userId));
    }

    /**
     * The admin's account moves to the new number. If that number already has an account, that one becomes the
     * admin. Calls requireMobile, AdminPhone.current, UserRepository.findByPhone, AdminPhone.change,
     * UserRepository.setContact, UserRepository.get and withRole.
     */
    void changeAdminPhone(Contact proven) {
        requireMobile(proven);
        Optional<AppUser> before = users.findByPhone(adminPhone.current());
        adminPhone.change(proven.value());
        if (users.findByPhone(proven.value()).isEmpty()) {
            before.ifPresent(admin -> users.setContact(admin.id(), proven));
        }
        before.ifPresent(admin -> withRole(users.get(admin.id())));
        users.findByPhone(proven.value()).ifPresent(this::withRole);
    }

    /** Throws when the contact is not a mobile number. */
    static void requireMobile(Contact contact) {
        if (contact.kind() != Contact.Kind.MOBILE) {
            throw ApiException.badRequest(Phone.MESSAGE);
        }
    }

    /** Saves the name and gives the changed account. Calls UserRepository.setName and UserRepository.get. */
    AppUser rename(long userId, String name) {
        users.setName(userId, name.trim());
        return users.get(userId);
    }

    /**
     * An admin has the admin mobile number, or an email listed in the settings. Calls AdminPhone.current,
     * UserRepository.setRole and UserRepository.get.
     */
    private AppUser withRole(AppUser user) {
        boolean admin = (user.email() != null && props.adminEmails().contains(user.email()))
                || (user.phone() != null && user.phone().equals(adminPhone.current()));
        String role = admin ? "ADMIN" : "CUSTOMER";
        if (!role.equals(user.role())) {
            users.setRole(user.id(), role);
        }
        return users.get(user.id());
    }
}
