package in.maitraautomobiles.store.booking;

/** A vehicle in a booking, with its price on the day it was booked. */
public record BookingItem(long vehicleId, String vehicleName, long price, long deposit) {}
