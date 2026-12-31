package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.auth.CustomerAccounts;
import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.vehicle.Vehicle;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Bookings that an admin makes for a customer, who then pays through a secret link without logging in. */
@Service
public class PaymentRequests {
    private static final int TOKEN_BYTES = 18;

    private final BookingRepository bookings;
    private final VehicleHolds holds;
    private final VehicleCatalog vehicles;
    private final CustomerAccounts customers;
    private final SecureRandom random = new SecureRandom();

    PaymentRequests(BookingRepository bookings, VehicleHolds holds, VehicleCatalog vehicles, CustomerAccounts customers) {
        this.bookings = bookings;
        this.holds = holds;
        this.vehicles = vehicles;
        this.customers = customers;
    }

    /** Takes the vehicle out of stock for a day, so that the customer has time to pay. */
    @Transactional
    Booking create(RequestInput in) {
        customers.checkNotAdmin(in.phone(), in.email());
        holds.releaseOverdue();
        Vehicle vehicle = vehicles.get(in.vehicleId());
        if (in.amount() > vehicle.price()) {
            throw ApiException.badRequest("The amount is more than the vehicle's price.");
        }
        if (vehicle.stock() < 1) {
            throw ApiException.conflict("This vehicle is not available right now.");
        }
        long id = bookings.insertRequest(in, newToken(), vehicle);
        holds.hold(id);
        bookings.holdForADay(id);
        return bookings.lock(id);
    }

    List<Booking> all() {
        return bookings.findRequests();
    }

    Booking get(String number) {
        return bookings.findByNumber(number).filter(b -> b.payToken() != null).orElseThrow(PaymentRequests::notFound);
    }

    /** The link is the only key to the booking, so nothing says whether another one exists. */
    public Booking byToken(String token) {
        return bookings.findByPayToken(token).orElseThrow(PaymentRequests::notFound);
    }

    /** Puts the vehicle back on sale and stops the link. */
    @Transactional
    Booking cancel(String number) {
        Booking b = bookings.lock(get(number).id());
        if (!b.status().canBePaid()) {
            throw ApiException.conflict("This request is already paid or closed.");
        }
        holds.release(b, BookingStatus.CANCELLED);
        return bookings.lock(b.id());
    }

    private String newToken() {
        byte[] token = new byte[TOKEN_BYTES];
        random.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    private static ApiException notFound() {
        return ApiException.notFound("This payment request");
    }
}
