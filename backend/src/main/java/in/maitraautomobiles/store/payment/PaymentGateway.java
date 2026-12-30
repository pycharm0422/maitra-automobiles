package in.maitraautomobiles.store.payment;

/** A company that collects money. To add one, implement this and give it its own controller for its replies. */
interface PaymentGateway {
    /** The name the pages use to pick the right payment window. */
    String mode();

    /** The key that the browser may see. Never the secret. */
    String publicKey();

    /** Asks the company to expect this amount and returns its order id. */
    String createOrder(String bookingNumber, long rupees);

    /** Whether this company made the order. After a change of company, an unpaid booking needs a new one. */
    boolean made(String orderId);
}
