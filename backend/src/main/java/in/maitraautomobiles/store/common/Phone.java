package in.maitraautomobiles.store.common;

/** The one rule for phone numbers, used by every form that asks for one. */
public final class Phone {
    /** People and browsers write numbers as 98765 43210, 09876543210, 919876543210 or +91-98765-43210. */
    public static final String PATTERN = "^ *((\\+?91|0)[ -]*)?[6-9]([ -]?\\d){9} *$";
    public static final String MESSAGE = "Enter a 10-digit Indian mobile number that starts with 6, 7, 8 or 9.";

    private Phone() {}

    /** Writes a number one way, such as +919876543210, so one person cannot have two accounts for it. */
    public static String normalise(String typed) {
        String digits = typed.trim().replaceFirst("^\\+91", "").replaceAll("\\D", "");
        return "+91" + (digits.length() > 10 ? digits.substring(digits.length() - 10) : digits);
    }

    /** The number as people in India write it, without the 91 in front. Calls normalise. */
    public static String local(String typed) {
        return normalise(typed).substring(3);
    }
}
