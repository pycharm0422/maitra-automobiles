package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.IndiaTime;
import in.maitraautomobiles.store.common.Rupees;
import in.maitraautomobiles.store.mail.EmailMessage;
import in.maitraautomobiles.store.mail.EmailQueue;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** Tells the customer and the admins about a payment that arrived or failed, after that is safely stored. */
@Component
class BookingEmails {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

    private final EmailQueue queue;
    private final AppProperties props;

    BookingEmails(EmailQueue queue, AppProperties props) {
        this.queue = queue;
        this.props = props;
    }

    /**
     * Emails the customer and every admin about a confirmed booking. Spring calls it once the booking is stored. Calls
     * vehicles, money, toCustomer and toAdmins.
     */
    @TransactionalEventListener
    void on(BookingConfirmed event) {
        Booking b = event.booking();
        String summary = vehicles(event.items()) + "\n\n" + money(b);
        toCustomer(b, "Booking " + b.number() + " is confirmed", "Your booking is confirmed.\n\n" + summary
                + "\n\nWe will call you on " + b.phone() + " about " + (b.balance() > 0 ? "the balance and " : "")
                + (b.atStore() ? "when to collect it at the store" : "delivery") + ".\n\n"
                + "See your booking: " + pageOf(b));

        boolean flagged = b.attention() != null;
        toAdmins("New booking " + b.number() + (flagged ? " needs attention" : ""),
                who(b) + "\n" + b.destination() + "\n\n" + summary
                        + (flagged ? "\n\nNeeds attention: " + b.attention() : ""));
    }

    /**
     * Emails the customer and every admin about a failed payment. Spring calls it once the failure is stored. Calls
     * vehicles, retry, toCustomer and toAdmins.
     */
    @TransactionalEventListener
    void on(PaymentFailed event) {
        Booking b = event.booking();
        String summary = vehicles(event.items()) + "\n\nAmount: " + Rupees.format(b.depositTotal()) + "\nReason: " + event.reason();
        toCustomer(b, "Payment for booking " + b.number() + " failed",
                "Your payment did not go through, so your booking is not confirmed yet.\n\n" + summary + "\n\n" + retry(b)
                        + "\n\nIf money left your account and does not come back, reply with your booking number or call us.");
        toAdmins("Payment failed for booking " + b.number(),
                who(b) + "\n\n" + summary + "\n\nThe customer can try again. Another failure of this booking sends no email.");
    }

    /** Tells the customer how to pay after a failure. Calls pageOf. */
    private String retry(Booking b) {
        String until = b.holdExpiresAt() == null ? ""
                : "\n\nWe keep the vehicle for you until " + TIME.format(b.holdExpiresAt().atZoneSameInstant(IndiaTime.ZONE)) + ".";
        // The page of a request that an admin made needs a new link, because each link works only once.
        return (b.payToken() == null ? "You can try again here: " + pageOf(b) : "To try again, ask the store for a new payment link.") + until;
    }

    /** Lists the vehicles with their prices, one on each line. Calls Rupees.format. */
    private static String vehicles(List<BookingItem> items) {
        return items.stream().map(i -> "- " + i.vehicleName() + ", price " + Rupees.format(i.price())).collect(Collectors.joining("\n"));
    }

    /** Says what was paid and what is left to pay. Calls Rupees.format. */
    private static String money(Booking b) {
        return b.balance() == 0 ? "Paid in full: " + Rupees.format(b.depositTotal())
                : "Deposit paid: " + Rupees.format(b.depositTotal()) + "\nBalance due: " + Rupees.format(b.balance());
    }

    /** Names the customer and gives their number, for the admin. */
    private static String who(Booking b) {
        return b.customerName() + ", " + b.phone();
    }

    /** Gives the address of the booking's page. */
    private String pageOf(Booking b) {
        return props.baseUrl() + "/bookings/" + b.number();
    }

    /** Writes to the customer, if the store knows their email. Calls EmailQueue.add. */
    private void toCustomer(Booking b, String subject, String text) {
        if (b.email() != null) {
            queue.add(new EmailMessage(b.email(), subject, "Hello " + b.customerName() + ",\n\n" + text + "\n\nMaitra Automobiles"));
        }
    }

    /** Writes to every admin, with a link to the bookings in the dashboard. Calls EmailQueue.add. */
    private void toAdmins(String subject, String text) {
        props.adminEmails().forEach(admin ->
                queue.add(new EmailMessage(admin, subject, text + "\n\n" + props.baseUrl() + "/admin/bookings")));
    }
}
