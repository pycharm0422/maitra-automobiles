package in.maitraautomobiles.store.booking;

import java.time.OffsetDateTime;

/** One booking as stored. Money is in whole rupees. The email is null for a customer who only uses a mobile number. */
public record Booking(long id, String number, long userId, String email, String customerName, String phone,
                      String address, String city, String state, String pincode, BookingStatus status, long priceTotal,
                      long depositTotal, String providerOrderId, boolean stockHeld, OffsetDateTime holdExpiresAt,
                      String attention, OffsetDateTime createdAt, OffsetDateTime paidAt) {
    public boolean paid() {
        return paidAt != null;
    }

    public long balance() {
        return priceTotal - depositTotal;
    }
}
