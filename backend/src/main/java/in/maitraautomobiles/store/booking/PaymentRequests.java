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

    /**
     * Takes the vehicle out of stock for a day, so that the customer has time to pay. Calls
     * CustomerAccounts.checkNotAdmin, VehicleHolds.releaseOverdue, VehicleCatalog.get, newToken,
     * BookingRepository.insertRequest, VehicleHolds.hold, BookingRepository.holdForADay and BookingRepository.lock.
     */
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
        long id = bookings.insertRequest(in, newToken(), newToken(), vehicle);
        holds.hold(id);
        bookings.holdForADay(id);
        return bookings.lock(id);
    }

    /** Gives the latest requests. Calls BookingRepository.findRequests. */
    List<Booking> all() {
        return bookings.findRequests();
    }

    /**
     * Finds a request by its booking number. A booking that a customer made is not one. Calls
     * BookingRepository.findByNumber.
     */
    Booking get(String number) {
        return bookings.findByNumber(number).filter(b -> b.payToken() != null).orElseThrow(PaymentRequests::notFound);
    }

    /**
     * The link is the only key to the booking, so nothing says whether another one exists. Calls
     * BookingRepository.findByPayToken.
     */
    public Booking byToken(String token) {
        return bookings.findByPayToken(token).orElseThrow(PaymentRequests::notFound);
    }

    /** Finds the booking of a link that was sent to the customer. Calls BookingRepository.findByLoginToken. */
    Booking byLoginToken(String token) {
        return bookings.findByLoginToken(token).orElseThrow(PaymentRequests::notFound);
    }

    /** Stops a customer whose request an admin has cancelled. */
    void checkNotCancelled(Booking b) {
        if (b.status() == BookingStatus.CANCELLED) {
            throw ApiException.conflict("This booking was cancelled. Ask the store for a new link if you still want the vehicle.");
        }
    }

    /**
     * Puts the booking in the account of the customer who signed in, so that it shows under their bookings. Calls
     * BookingRepository.lock and setUser. A booking that somebody has paid for never changes hands.
     */
    @Transactional
    void giveTo(Booking booking, long userId) {
        Booking b = bookings.lock(booking.id());
        if (!b.paid()) {
            bookings.setUser(b.id(), userId);
        } else if (b.userId() != userId) {
            throw ApiException.conflict("This booking is already paid.");
        }
    }

    /** Puts the vehicle back on sale and stops the link. Calls get, BookingRepository.lock and VehicleHolds.release. */
    @Transactional
    Booking cancel(String number) {
        Booking b = bookings.lock(get(number).id());
        if (!b.status().canBePaid()) {
            throw ApiException.conflict("This request is already paid or closed.");
        }
        holds.release(b, BookingStatus.CANCELLED);
        return bookings.lock(b.id());
    }

    /** Makes a secret text for a link, too long to guess, from Java's secure random numbers. */
    private String newToken() {
        byte[] token = new byte[TOKEN_BYTES];
        random.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    /** Makes the error for a request that does not exist. */
    private static ApiException notFound() {
        return ApiException.notFound("This payment request");
    }
}
