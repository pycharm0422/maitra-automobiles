package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.auth.CustomerAccounts;
import in.maitraautomobiles.store.cart.CartService;
import in.maitraautomobiles.store.common.ApiException;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What the payment side may do to a booking. It knows nothing about which payment company is used. */
@Service
public class BookingPayments {
    private final BookingRepository bookings;
    private final VehicleHolds holds;
    private final CartService cart;
    private final CustomerAccounts customers;
    private final ApplicationEventPublisher events;

    BookingPayments(BookingRepository bookings, VehicleHolds holds, CartService cart, CustomerAccounts customers,
                    ApplicationEventPublisher events) {
        this.bookings = bookings;
        this.holds = holds;
        this.cart = cart;
        this.customers = customers;
        this.events = events;
    }

    /**
     * Gets a booking ready for a payment attempt, taking its vehicles again if the hold ran out. Calls
     * BookingRepository.lock, BookingRepository.startHold and VehicleHolds.hold.
     */
    @Transactional
    public Booking prepare(Booking booking) {
        Booking b = bookings.lock(booking.id());
        if (!b.status().canBePaid()) {
            throw ApiException.conflict("This booking is already paid or closed.");
        }
        if (b.stockHeld()) {
            bookings.startHold(b.id());
        } else {
            holds.hold(b.id());
        }
        return bookings.lock(b.id());
    }

    /**
     * Remembers the payment company's order for this booking, unless another request was faster. Returns the one order
     * that everybody must use. Calls BookingRepository.setProviderOrder.
     */
    public String saveProviderOrder(Booking booking, String orderId) {
        return bookings.setProviderOrder(booking.id(), booking.providerOrderId(), orderId);
    }

    /** Finds the booking that a payment company's order belongs to. Calls BookingRepository.findByProviderOrder. */
    public Optional<Booking> byProviderOrder(String orderId) {
        return bookings.findByProviderOrder(orderId);
    }

    /**
     * Confirms a booking for a payment that has already been verified and is being reported for the first time.
     * Calls BookingRepository.lock, BookingRepository.setAttention, CustomerAccounts.register,
     * BookingRepository.setUser, VehicleHolds.tryTake, warning, BookingRepository.confirm,
     * BookingRepository.findItems and CartService.remove.
     */
    @Transactional
    public void confirm(long bookingId, String paymentId) {
        Booking b = bookings.lock(bookingId);
        if (b.paid()) {
            bookings.setAttention(b.id(), "Paid twice. Refund payment " + paymentId + " in Razorpay.");
            return;
        }
        long customer = b.userId() != null ? b.userId() : customers.register(b.customerName(), b.phone(), b.email());
        bookings.setUser(b.id(), customer);
        // The customer may have paid after the hold ran out. Take the vehicles again if they are still there.
        boolean held = b.stockHeld() || holds.tryTake(b.id());
        bookings.confirm(b.id(), held, warning(b.status(), held));
        var items = bookings.findItems(b.id());
        cart.remove(customer, items.stream().map(BookingItem::vehicleId).toList());
        events.publishEvent(new BookingConfirmed(bookings.lock(b.id()), items));
    }

    /**
     * Announces the first failed payment of a booking, unless the customer has paid meanwhile. Calls
     * BookingRepository.lock and BookingRepository.findItems.
     */
    @Transactional
    public void failed(long bookingId, String reason) {
        Booking b = bookings.lock(bookingId);
        if (b.status().canBePaid()) {
            events.publishEvent(new PaymentFailed(b, bookings.findItems(b.id()), reason));
        }
    }

    /** What the admin must know about a payment that came late. Nothing when all is well. */
    private static String warning(BookingStatus before, boolean held) {
        if (!held) {
            return "Paid after the hold ended and a vehicle is no longer in stock. Call the customer, or refund in Razorpay.";
        }
        return before == BookingStatus.CANCELLED
                ? "Paid after this booking was cancelled. Call the customer, or cancel it again and refund in Razorpay." : null;
    }
}
