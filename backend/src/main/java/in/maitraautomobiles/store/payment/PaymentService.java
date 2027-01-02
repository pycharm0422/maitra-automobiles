package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingPayments;
import in.maitraautomobiles.store.booking.PayMethod;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The steps of a payment that are the same for every payment company. */
@Service
class PaymentService {
    /** What the browser needs to open the payment window. The amount is in paise. */
    record Checkout(String mode, String keyId, String orderId, long amount, String bookingNumber, String customerName,
                    String phone, String email, PayMethod payMethod) {}

    private final PaymentGateway gateway;
    private final PaymentRepository payments;
    private final BookingPayments bookings;

    PaymentService(PaymentGateway gateway, PaymentRepository payments, BookingPayments bookings) {
        this.gateway = gateway;
        this.payments = payments;
        this.bookings = bookings;
    }

    /**
     * A retry uses the same order, so the company itself can refuse to take the money twice. When two people press Pay
     * at the same moment, both get the order that was stored first. The other order is never shown to anybody, so
     * nobody can pay it. Calls BookingPayments.prepare, PaymentGateway.made, PaymentGateway.createOrder, BookingPayments.saveProviderOrder,
     * PaymentGateway.mode and PaymentGateway.publicKey.
     */
    Checkout start(Booking booking) {
        Booking b = bookings.prepare(booking);
        String orderId = b.providerOrderId();
        if (orderId == null || !gateway.made(orderId)) {
            orderId = bookings.saveProviderOrder(b, gateway.createOrder(b.number(), b.depositTotal()));
        }
        return new Checkout(gateway.mode(), gateway.publicKey(), orderId, b.depositTotal() * 100, b.number(),
                b.customerName(), b.phone(), b.email(), b.payMethod() == null ? PayMethod.ANY : b.payMethod());
    }

    /**
     * Call this only for a payment that has been verified. The browser and the company both report each payment, so a
     * repeat changes nothing.
     * Calls PaymentRepository.addSuccess and BookingPayments.confirm.
     */
    @Transactional
    public void succeeded(Booking booking, String paymentId, String method) {
        if (payments.addSuccess(booking.id(), paymentId, booking.depositTotal(), method)) {
            bookings.confirm(booking.id(), paymentId);
        }
    }

    /**
     * Keeps a record of a failed try. The vehicles stay held, so the customer can try again. Only the first one is
     * announced, so nobody gets an email for every try. Calls PaymentRepository.addFailure and BookingPayments.failed.
     */
    @Transactional
    public void failed(Booking booking, String paymentId, String method, String reason) {
        if (payments.addFailure(booking.id(), paymentId, booking.depositTotal(), method, reason)) {
            bookings.failed(booking.id(), reason);
        }
    }
}
