package in.maitraautomobiles.store.common;

/** The one rule for phone numbers, used by every form that asks for one. */
public final class Phone {
    public static final String PATTERN = "^(\\+91[ -]?)?[6-9]\\d{4}[ -]?\\d{5}$";
    public static final String MESSAGE = "Enter a 10-digit Indian mobile number.";

    private Phone() {}
}
