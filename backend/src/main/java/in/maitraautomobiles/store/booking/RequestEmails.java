package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.Rupees;
import in.maitraautomobiles.store.mail.EmailSender;
import org.springframework.stereotype.Component;

/** Sends a customer the link to pay for a booking that an admin made. */
@Component
class RequestEmails {
    private final EmailSender email;

    RequestEmails(EmailSender email) {
        this.email = email;
    }

    void send(Booking b, String vehicle, String storeAddress) {
        email.send(b.email(), "Pay " + Rupees.format(b.depositTotal()) + " to book your " + vehicle,
                "Hello " + b.customerName() + ",\n\nPlease pay " + Rupees.format(b.depositTotal()) + " to book your " + vehicle
                        + ".\n\nPay here: " + storeAddress + "/pay/" + b.payToken()
                        + "\n\nBalance due later: " + Rupees.format(b.balance())
                        + "\nWe keep the vehicle for you for 24 hours.\n\nMaitra Automobiles");
    }
}
