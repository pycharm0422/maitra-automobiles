package in.maitraautomobiles.store.booking;

import java.util.List;

/** Announced when the first payment for a booking fails. Further tries that fail are not announced. */
public record PaymentFailed(Booking booking, List<BookingItem> items, String reason) {}
