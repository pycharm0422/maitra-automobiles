package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.Phone;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Turns what a person typed into a contact, or explains what is wrong with it. */
@Component
class ContactReader {
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    private final AdminPhone adminPhone;

    ContactReader(AdminPhone adminPhone) {
        this.adminPhone = adminPhone;
    }

    /**
     * Recognises an email or a mobile number, and writes it the one way that the store uses. Calls Phone.normalise,
     * AdminPhone.withoutAlias and AdminPhone.allows.
     */
    Contact read(String typed) {
        String s = typed == null ? "" : typed.trim();
        if (s.length() <= 254 && EMAIL.matcher(s).matches()) {
            return new Contact(Contact.Kind.EMAIL, s.toLowerCase(Locale.ROOT));
        }
        if (s.matches("[+\\d -]{1,20}")) {
            String number = adminPhone.withoutAlias(Phone.normalise(s));
            if (s.matches(Phone.PATTERN) || adminPhone.allows(number)) {
                return new Contact(Contact.Kind.MOBILE, number);
            }
            throw ApiException.badRequest(Phone.MESSAGE);
        }
        throw ApiException.badRequest(s.contains("@") ? "Enter a valid email." : "Enter a valid email or mobile number.");
    }
}
