package in.maitraautomobiles.store.booking;

/** One way of getting a payment link to a customer. To add another way, add a class that implements this. */
interface RequestSender {
    /** Says which way this class handles. RequestDelivery calls it to find the right class. */
    Channel channel();

    /**
     * Sends the message. Returns null when it is on its way, or the address of an app that the admin must open to
     * send it there.
     */
    String send(Booking booking, RequestMessage message);
}
