package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Service;

/**
 * Logging in through a link that an admin sent. The link carries a one-time code for the contact that it was sent to, so
 * opening it proves that contact, just like typing the code on the login page.
 */
@Service
public class LinkLogin {
    private final ContactReader contacts;
    private final LoginCodeService codes;
    private final CustomerAccounts customers;
    private final AccountService accounts;
    private final SessionOpener sessions;

    LinkLogin(ContactReader contacts, LoginCodeService codes, CustomerAccounts customers, AccountService accounts,
              SessionOpener sessions) {
        this.contacts = contacts;
        this.codes = codes;
        this.customers = customers;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    /** Makes a code that works once, for 10 minutes. Calls LoginCodeService.issue. An older code for this contact stops working. */
    public String newCode(String contact) {
        return codes.issue(contacts.read(contact));
    }

    /**
     * Checks the code and gives the customer's account. Calls LoginCodeService.verify for the code,
     * CustomerAccounts.registerIfNew to open an account for someone new, and AccountService.signIn to find it.
     *
     * <p>When an account has only one of the two contacts, the customer gets the account of the contact that they proved.
     * A wrong email typed by an admin can then never open somebody else's account. Admin accounts are refused, because
     * they must log in themselves.
     */
    public AppUser signIn(String contact, String code, String name, String phone, String email) {
        if (contact == null) {
            throw ApiException.badRequest("This link is not complete. Open the whole link from the message.");
        }
        customers.checkNotAdmin(phone, email);
        Contact proven = contacts.read(contact);
        codes.verify(proven, code);
        customers.registerIfNew(name, phone, email);
        AppUser user = accounts.signIn(proven, name);
        if (user.admin()) {
            throw ApiException.badRequest("This is an admin's account. Log in on the login page.");
        }
        return user;
    }

    /** Starts the logged-in session in the visitor's browser. Calls SessionOpener.open. */
    public void open(AppUser user, HttpServletRequest request, HttpServletResponse response) {
        sessions.open(user, request, response);
    }
}
