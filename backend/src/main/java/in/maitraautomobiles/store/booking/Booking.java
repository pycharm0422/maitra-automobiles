package in.maitraautomobiles.store.booking;

import java.time.OffsetDateTime;

/**
 * One booking as stored. Money is in whole rupees. The email is null for a customer who only uses a mobile number, and
 * the address is null for one who collects the vehicle at the store.
 */
public record Booking(long id, String number, long userId, String email, String customerName, String phone,
                      boolean atStore, String address, String city, String state, String pincode, BookingStatus status, long priceTotal,
                      long depositTotal, String providerOrderId, boolean stockHeld, OffsetDateTime holdExpiresAt,
                      String attention, OffsetDateTime createdAt, OffsetDateTime paidAt) {
    public boolean paid() {
        return paidAt != null;
    }

    /** Where the vehicle goes, in one line. */
    public String destination() {
        return atStore ? "Collects at the store" : address + ", " + city + ", " + state + " " + pincode;
    }

    public long balance() {
        return priceTotal - depositTotal;
    }
}
