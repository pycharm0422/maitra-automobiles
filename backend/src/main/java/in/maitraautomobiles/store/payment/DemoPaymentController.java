package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingService;
import in.maitraautomobiles.store.common.ApiException;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** The buttons on the pretend payment screen. This does not exist when real payments are on. */
@RestController
@ConditionalOnProperty(name = "app.payments.mode", havingValue = "demo")
class DemoPaymentController {
    record Choice(boolean success) {}

    private final PaymentService payments;
    private final BookingService bookings;

    DemoPaymentController(PaymentService payments, BookingService bookings) {
        this.payments = payments;
        this.bookings = bookings;
    }

    @PostMapping("/api/bookings/{number}/demo-payment")
    void choose(@PathVariable String number, @RequestBody Choice in, @AuthenticationPrincipal AppUser user) {
        Booking b = bookings.ofCustomer(user.id(), number);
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
