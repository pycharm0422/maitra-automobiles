package in.maitraautomobiles.store.common;

/** The one rule for phone numbers, used by every form that asks for one. */
public final class Phone {
    public static final String PATTERN = "^(\\+91[ -]?)?[6-9]\\d{4}[ -]?\\d{5}$";
    public static final String MESSAGE = "Enter a 10-digit Indian mobile number.";

    private Phone() {}

    /** Writes a valid number one way, such as +919876543210, so one person cannot have two accounts for it. */
    public static String normalise(String valid) {
        String digits = valid.replaceAll("\\D", "");
        return "+91" + digits.substring(digits.length() - 10);
    }
}
