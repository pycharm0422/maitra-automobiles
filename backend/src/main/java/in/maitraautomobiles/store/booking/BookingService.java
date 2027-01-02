package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.cart.CartService;
import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.vehicle.Vehicle;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Starts, reads and moves bookings. What happens when money arrives is in BookingPayments. */
@Service
public class BookingService {
    private final BookingRepository bookings;
    private final VehicleHolds holds;
    private final CartService cart;

    BookingService(BookingRepository bookings, VehicleHolds holds, CartService cart) {
        this.bookings = bookings;
        this.holds = holds;
        this.cart = cart;
    }

    /** Gives every booking, newest first. Calls BookingRepository.findAll. */
    public List<Booking> all() {
        return bookings.findAll();
    }

    /** Gives the bookings of one customer. Calls BookingRepository.findByUser. */
    List<Booking> ofCustomer(long userId) {
        return bookings.findByUser(userId);
    }

    /** Another customer's booking looks the same as one that does not exist. Calls BookingRepository.findByNumber. */
    public Booking ofCustomer(long userId, String number) {
        return bookings.findByNumber(number).filter(b -> b.userId() != null && b.userId() == userId).orElseThrow(BookingService::notFound);
    }

    /** Finds any booking by its number, for the admin. Calls BookingRepository.findByNumber. */
    Booking get(String number) {
        return bookings.findByNumber(number).orElseThrow(BookingService::notFound);
    }

    /** Gives the vehicles of a booking. Calls BookingRepository.findItems. */
    public List<BookingItem> itemsOf(Booking booking) {
        return bookings.findItems(booking.id());
    }

    /**
     * Turns the customer's cart into a booking and holds its vehicles while they pay. Calls
     * VehicleHolds.releaseOverdue, VehicleHolds.releaseUnpaidOf, CartService.of, BookingRepository.insert,
     * VehicleHolds.hold and BookingRepository.lock.
     */
    @Transactional
    public Booking startFromCart(long userId, ContactDetails contact, PayPlan plan) {
        holds.releaseOverdue();
        // Checking out again replaces the customer's earlier unpaid booking, so it does not hold a second vehicle.
        holds.releaseUnpaidOf(userId);
        List<Vehicle> vehicles = cart.of(userId);
        if (vehicles.isEmpty()) {
            throw ApiException.badRequest("Your cart is empty.");
        }
        long id = bookings.insert(userId, contact, plan, vehicles);
        holds.hold(id);
        return bookings.lock(id);
    }

    /**
     * Moves a paid booking to its next step. Cancelling also puts its vehicles back on sale. Calls get,
     * BookingRepository.lock, VehicleHolds.release and BookingRepository.changeStatus.
     */
    @Transactional
    public Booking changeStatus(String number, BookingStatus next) {
        Booking b = bookings.lock(get(number).id());
        if (!b.status().canChangeTo(next)) {
            throw ApiException.conflict("Only a paid booking that is still open can be changed.");
        }
        if (next == BookingStatus.CANCELLED) {
            holds.release(b, next);
        } else {
            bookings.changeStatus(b.id(), next);
        }
        return bookings.lock(b.id());
    }

    /** Removes the admin's warning from a booking. Calls get and BookingRepository.setAttention. */
    void clearAttention(String number) {
        bookings.setAttention(get(number).id(), null);
    }

    /** Makes the error for a booking that does not exist. */
    private static ApiException notFound() {
        return ApiException.notFound("This booking");
    }
}
