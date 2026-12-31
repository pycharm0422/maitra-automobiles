package in.maitraautomobiles.store.booking;

/** The ways to send a payment link to a customer. Each one proves a different contact when the customer opens the link. */
public enum Channel {
    EMAIL, WHATSAPP;

    /** Gives the contact that this way reaches, by reading it from the booking. Null when the booking does not have it. */
    String contact(Booking b) {
        return this == EMAIL ? b.email() : b.phone();
    }
}
