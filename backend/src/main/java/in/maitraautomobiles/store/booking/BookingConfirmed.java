package in.maitraautomobiles.store.booking;

import java.util.List;

/** Announced once for each booking, when its payment has arrived. */
public record BookingConfirmed(Booking booking, List<BookingItem> items) {}
