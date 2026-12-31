package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.Rupees;
import in.maitraautomobiles.store.mail.EmailSender;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Tells the customer and the admins about a confirmed booking, after it is safely stored. */
@Component
class BookingEmails {
    private static final Logger log = LoggerFactory.getLogger(BookingEmails.class);

    private final EmailSender email;
    private final AppProperties props;

    BookingEmails(EmailSender email, AppProperties props) {
        this.email = email;
        this.props = props;
    }

    /**
     * Emails the customer and every admin. Spring calls it once the confirmed booking is stored. Calls Rupees.format
     * and sendQuietly.
     */
    @TransactionalEventListener
    void on(BookingConfirmed event) {
        Booking b = event.booking();
        String summary = event.items().stream()
                .map(i -> "- " + i.vehicleName() + ", price " + Rupees.format(i.price()))
                .collect(Collectors.joining("\n"))
                + "\n\nDeposit paid: " + Rupees.format(b.depositTotal())
                + "\nBalance due: " + Rupees.format(b.balance());

        if (b.email() != null) {
            sendQuietly(b.email(), "Booking " + b.number() + " is confirmed",
                    "Hello " + b.customerName() + ",\n\nYour booking is confirmed.\n\n" + summary
                            + "\n\nWe will call you on " + b.phone() + " about the balance and "
                            + (b.atStore() ? "when to collect it at the store" : "delivery") + ".\n\n"
                            + "See your booking: " + props.baseUrl() + "/bookings/" + b.number() + "\n\nMaitra Automobiles");
        }

        boolean flagged = b.attention() != null;
        for (String admin : props.adminEmails()) {
            sendQuietly(admin, "New booking " + b.number() + (flagged ? " needs attention" : ""),
                    b.customerName() + ", " + b.phone() + "\n" + b.destination() + "\n\n" + summary
                            + (flagged ? "\n\nNeeds attention: " + b.attention() : "")
                            + "\n\n" + props.baseUrl() + "/admin/bookings");
        }
    }

    /** A booking must stand even when its email fails, so problems are only logged. Calls EmailSender.send. */
    private void sendQuietly(String to, String subject, String text) {
        try {
            email.send(to, subject, text);
        } catch (RuntimeException e) {
            log.error("Could not send the email \"{}\"", subject, e);
        }
    }
}
