package in.maitraautomobiles.store.common;

import java.text.NumberFormat;
import java.util.Locale;

public final class Rupees {
    private Rupees() {}

    /** Writes an amount the Indian way, such as ₹1,05,000. */
    public static String format(long amount) {
        return "\u20B9" + NumberFormat.getIntegerInstance(Locale.forLanguageTag("en-IN")).format(amount);
    }
}
