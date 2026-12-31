package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingItem;
import in.maitraautomobiles.store.booking.BookingService;
import in.maitraautomobiles.store.booking.BookingStatus;
import in.maitraautomobiles.store.booking.PayMethod;
import in.maitraautomobiles.store.booking.PaymentRequests;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PaymentController {
    record PayView(String number, BookingStatus status, List<BookingItem> items, long priceTotal, long depositTotal,
                   String customerName, PayMethod payMethod, OffsetDateTime paidAt) {}

    private final PaymentService payments;
    private final PaymentRepository history;
    private final BookingService bookings;
    private final PaymentRequests requests;

    PaymentController(PaymentService payments, PaymentRepository history, BookingService bookings,
                      PaymentRequests requests) {
        this.payments = payments;
        this.history = history;
        this.bookings = bookings;
        this.requests = requests;
    }

    /** Starts a payment for a logged-in customer. Calls BookingService.ofCustomer and PaymentService.start. */
    @PostMapping("/api/bookings/{number}/pay")
    PaymentService.Checkout start(@PathVariable String number, @AuthenticationPrincipal AppUser user) {
        return payments.start(bookings.ofCustomer(user.id(), number));
    }

    /**
     * The page behind the link that an admin sent. It needs no login, so it shows no phone number or email. Calls
     * PaymentRequests.byToken and BookingService.itemsOf.
     */
    @GetMapping("/api/pay/{token}")
    PayView request(@PathVariable String token) {
        Booking b = requests.byToken(token);
        return new PayView(b.number(), b.status(), bookings.itemsOf(b), b.priceTotal(), b.depositTotal(), b.customerName(),
                b.payMethod(), b.paidAt());
    }

    /**
     * Starts a payment from the page behind a QR code, which has no login. Calls PaymentRequests.byToken and
     * PaymentService.start.
     */
    @PostMapping("/api/pay/{token}/pay")
    PaymentService.Checkout startRequest(@PathVariable String token) {
        return payments.start(requests.byToken(token));
    }

    /** Gives every payment to the dashboard, including the failed ones. Calls PaymentRepository.findAll. */
    @GetMapping("/api/admin/payments")
    List<PaymentRepository.Payment> all() {
        return history.findAll();
    }
}
