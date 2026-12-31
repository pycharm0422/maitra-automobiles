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

    public List<Booking> all() {
        return bookings.findAll();
    }

    List<Booking> ofCustomer(long userId) {
        return bookings.findByUser(userId);
    }

    /** Another customer's booking looks the same as one that does not exist. */
    public Booking ofCustomer(long userId, String number) {
        return bookings.findByNumber(number).filter(b -> b.userId() != null && b.userId() == userId).orElseThrow(BookingService::notFound);
    }

    Booking get(String number) {
        return bookings.findByNumber(number).orElseThrow(BookingService::notFound);
    }

    public List<BookingItem> itemsOf(Booking booking) {
        return bookings.findItems(booking.id());
    }

    @Transactional
    public Booking startFromCart(long userId, ContactDetails contact) {
        holds.releaseOverdue();
        // Checking out again replaces the customer's earlier unpaid booking, so it does not hold a second vehicle.
        holds.releaseUnpaidOf(userId);
        List<Vehicle> vehicles = cart.of(userId);
        if (vehicles.isEmpty()) {
            throw ApiException.badRequest("Your cart is empty.");
        }
        long id = bookings.insert(userId, contact, vehicles);
        holds.hold(id);
        return bookings.lock(id);
    }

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

    void clearAttention(String number) {
        bookings.setAttention(get(number).id(), null);
    }

    private static ApiException notFound() {
        return ApiException.notFound("This booking");
    }
}
