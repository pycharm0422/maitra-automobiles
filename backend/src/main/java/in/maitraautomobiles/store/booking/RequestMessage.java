package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.Rupees;

/** The words that a customer gets with a payment link. */
record RequestMessage(String subject, String text) {
    /** Writes the message for one booking. Calls Rupees.format for the amount, and puts the code in the link and in the text. */
    static RequestMessage write(Booking b, String vehicle, Channel channel, String code, String storeAddress) {
        String link = storeAddress + "/pay-link/" + b.loginToken() + "?otp=" + code + "&via=" + channel.name().toLowerCase();
        return new RequestMessage("Pay " + Rupees.format(b.depositTotal()) + " to book your " + vehicle,
                "Hello " + b.customerName() + ",\n\nPlease pay " + Rupees.format(b.depositTotal()) + " to book your " + vehicle
                        + " at Maitra Automobiles.\n\nOpen this link to sign in and pay:\n" + link
                        + "\n\nYour OTP is " + code + ". The link and the OTP work once, for 10 minutes. Do not share them with anyone.");
    }
}
