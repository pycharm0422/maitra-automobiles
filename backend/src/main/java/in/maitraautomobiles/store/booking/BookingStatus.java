package in.maitraautomobiles.store.booking;

import java.util.Set;

public enum BookingStatus {
    PENDING_PAYMENT, EXPIRED, CONFIRMED, READY, DELIVERED, CANCELLED;

    private static final Set<BookingStatus> OPEN = Set.of(CONFIRMED, READY, DELIVERED);

    /** An expired booking can still be paid, if its vehicles are still in stock. */
    boolean canBePaid() {
        return this == PENDING_PAYMENT || this == EXPIRED;
    }

    /** Admins move a paid booking between the open steps, or cancel it. Cancelling is final. */
    boolean canChangeTo(BookingStatus next) {
        return OPEN.contains(this) && (OPEN.contains(next) || next == CANCELLED);
    }
}
