package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.Phone;
import java.util.Locale;
import java.util.regex.Pattern;

/** An email or a mobile number that a person logs in with, always written the same way. */
record Contact(Kind kind, String value) {
    enum Kind { EMAIL, MOBILE }

    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+'-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

    static Contact parse(String typed) {
        String s = typed == null ? "" : typed.trim();
        if (s.length() <= 254 && EMAIL.matcher(s).matches()) {
            return new Contact(Kind.EMAIL, s.toLowerCase(Locale.ROOT));
        }
        if (s.matches(Phone.PATTERN)) {
            return new Contact(Kind.MOBILE, Phone.normalise(s));
        }
        throw ApiException.badRequest(s.contains("@") ? "Enter a valid email." : "Enter a valid email or a 10-digit Indian mobile number.");
    }
}
