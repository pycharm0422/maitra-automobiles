package in.maitraautomobiles.store.booking;

import java.time.OffsetDateTime;

/**
 * One booking as stored. Money is in whole rupees. The deposit is what is paid online, which can be the full price. The email is null for a customer who only uses a mobile number, and
 * the address is null for one who collects the vehicle at the store.
 * A booking that an admin made has two tokens: one for the QR code, and
 * one for the link that signs the customer in. It has no user until the customer signs in or pays.
 */
public record Booking(long id, String number, Long userId, String email, String customerName, String phone,
                      boolean atStore, String address, String city, String state, String pincode, BookingStatus status, long priceTotal,
                      long depositTotal, String providerOrderId, boolean stockHeld, OffsetDateTime holdExpiresAt,
                      String attention, OffsetDateTime createdAt, OffsetDateTime paidAt,
                      String payToken, String loginToken, PayMethod payMethod) {
    /** Says whether money has arrived for this booking. */
    public boolean paid() {
        return paidAt != null;
    }

    /** Where the vehicle goes, in one line. */
    public String destination() {
        return atStore ? "Collects at the store" : address + ", " + city + ", " + state + " " + pincode;
    }

    /** Works out what the customer still has to pay at the store. Nothing when they chose to pay the full price online. */
    public long balance() {
        return priceTotal - depositTotal;
    }
}
