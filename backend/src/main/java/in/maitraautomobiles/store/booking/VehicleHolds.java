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

    void hold(long bookingId) {
        if (!tryTake(bookingId)) {
            throw ApiException.conflict("A vehicle in this booking has just been booked by someone else. "
                    + "Please remove it from your cart, or send us an enquiry.");
        }
        bookings.startHold(bookingId);
    }

    boolean tryTake(long bookingId) {
        return stock.takeOneOfEach(vehicleIds(bookingId));
    }

    /** Ends a booking and puts back any vehicles it was holding. */
    void release(Booking booking, BookingStatus endedAs) {
        if (booking.stockHeld()) {
            stock.giveBackOneOfEach(vehicleIds(booking.id()));
        }
        bookings.close(booking.id(), endedAs);
    }

    void releaseOverdue() {
        bookings.lockOverdue().forEach(this::expire);
    }

    void releaseUnpaidOf(long userId) {
        bookings.lockUnpaidOf(userId).forEach(this::expire);
    }

    private void expire(long bookingId) {
        release(bookings.lock(bookingId), BookingStatus.EXPIRED);
    }

    private List<Long> vehicleIds(long bookingId) {
        return bookings.findItems(bookingId).stream().map(BookingItem::vehicleId).toList();
    }
}
