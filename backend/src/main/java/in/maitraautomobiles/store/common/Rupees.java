package in.maitraautomobiles.store.common;

public final class Rupees {
    private Rupees() {}

    /** Writes an amount the Indian way, such as ₹1,05,000. Java's own number formats can only group by thousands. */
    public static String format(long amount) {
        return "\u20B9" + Long.toString(amount).replaceAll("(?<=\\d)(?=(\\d\\d)*\\d{3}$)", ",");
    }
}
