package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.vehicle.VehicleStock;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps a booking's vehicles out of stock while the customer pays, so two people cannot pay for the last one.
 * A hold lasts 30 minutes from the latest payment attempt.
 */
@Component
@Transactional
class VehicleHolds {
    private final BookingRepository bookings;
    private final VehicleStock stock;

    VehicleHolds(BookingRepository bookings, VehicleStock stock) {
        this.bookings = bookings;
        this.stock = stock;
    }

    /**
     * Takes the vehicles of a booking out of stock. Throws when one has just been sold. Calls tryTake and
     * BookingRepository.startHold.
     */
    void hold(long bookingId) {
        if (!tryTake(bookingId)) {
            throw ApiException.conflict("A vehicle in this booking has just been booked by someone else. "
                    + "Please remove it from your cart, or send us an enquiry.");
        }
        bookings.startHold(bookingId);
    }

    /**
     * Takes the vehicles of a booking out of stock, or none of them. Returns whether it could. Calls vehicleIds and
     * VehicleStock.takeOneOfEach.
     */
    boolean tryTake(long bookingId) {
        return stock.takeOneOfEach(vehicleIds(bookingId));
    }

    /**
     * Ends a booking and puts back any vehicles it was holding. Calls vehicleIds, VehicleStock.giveBackOneOfEach and
     * BookingRepository.close.
     */
    void release(Booking booking, BookingStatus endedAs) {
        if (booking.stockHeld()) {
            stock.giveBackOneOfEach(vehicleIds(booking.id()));
        }
        bookings.close(booking.id(), endedAs);
    }

    /** Ends every unpaid booking whose time has run out. Calls BookingRepository.lockOverdue and expire. */
    void releaseOverdue() {
        bookings.lockOverdue().forEach(this::expire);
    }

    /**
     * Ends the unpaid bookings that a customer made from their cart. Calls BookingRepository.lockUnpaidOf and
     * expire.
     */
    void releaseUnpaidOf(long userId) {
        bookings.lockUnpaidOf(userId).forEach(this::expire);
    }

    /** Ends one booking because nobody paid. Calls BookingRepository.lock and release. */
    private void expire(long bookingId) {
        release(bookings.lock(bookingId), BookingStatus.EXPIRED);
    }

    /** Gives the ids of the vehicles in a booking. Calls BookingRepository.findItems. */
    private List<Long> vehicleIds(long bookingId) {
        return bookings.findItems(bookingId).stream().map(BookingItem::vehicleId).toList();
    }
}
