package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingService;
import in.maitraautomobiles.store.booking.PaymentRequests;
import in.maitraautomobiles.store.common.ApiException;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The buttons on the pretend payment screen. This does not exist when real payments are on. */
@RestController
@OnPaymentMode("demo")
class DemoPaymentController {
    record Choice(boolean success) {}

    private final PaymentService payments;
    private final BookingService bookings;
    private final PaymentRequests requests;

    DemoPaymentController(PaymentService payments, BookingService bookings, PaymentRequests requests) {
        this.payments = payments;
        this.bookings = bookings;
        this.requests = requests;
    }

    /**
     * Handles the button that a logged-in customer pressed on the pretend screen. Calls BookingService.ofCustomer
     * and finish.
     */
    @PostMapping("/api/bookings/{number}/demo-payment")
    void choose(@PathVariable String number, @RequestBody Choice in, @AuthenticationPrincipal AppUser user) {
        finish(bookings.ofCustomer(user.id(), number), in);
    }

    /** Does the same for the page behind a QR code, which has no login. Calls PaymentRequests.byToken and finish. */
    @PostMapping("/api/pay/{token}/demo-payment")
    void chooseForRequest(@PathVariable String token, @RequestBody Choice in) {
        finish(requests.byToken(token), in);
    }

    /** Records the pretend payment as paid or failed. Calls PaymentService.succeeded and PaymentService.failed. */
    private void finish(Booking b, Choice in) {
        if (b.providerOrderId() == null) {
            throw ApiException.badRequest("Start the payment first.");
        }
        String paymentId = "demo_pay_" + UUID.randomUUID().toString().substring(0, 8);
        if (in.success()) {
            payments.succeeded(b, paymentId, "demo");
        } else if (!b.paid()) {
            payments.failed(b, paymentId, "demo", "The bank declined the payment (demo).");
        }
    }
}
