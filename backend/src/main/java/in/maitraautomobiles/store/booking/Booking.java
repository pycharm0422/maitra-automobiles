package in.maitraautomobiles.store.booking;

import java.time.OffsetDateTime;

/**
 * One booking as stored. Money is in whole rupees. The email is null for a customer who only uses a mobile number, and
 * the address is null for one who collects the vehicle at the store.
 * A booking that an admin made has a pay token, and no user until it is paid.
 */
public record Booking(long id, String number, Long userId, String email, String customerName, String phone,
                      boolean atStore, String address, String city, String state, String pincode, BookingStatus status, long priceTotal,
                      long depositTotal, String providerOrderId, boolean stockHeld, OffsetDateTime holdExpiresAt,
                      String attention, OffsetDateTime createdAt, OffsetDateTime paidAt,
                      String payToken, PayMethod payMethod) {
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
