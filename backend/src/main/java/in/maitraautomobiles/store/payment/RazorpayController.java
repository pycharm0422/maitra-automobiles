package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingService;
import in.maitraautomobiles.store.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** What the customer's browser reports after Razorpay's window closes. */
@RestController
@ConditionalOnProperty(name = "app.payments.mode", havingValue = "razorpay")
class RazorpayController {
    record Success(@NotBlank @Size(max = 100) String paymentId, @NotBlank @Size(max = 200) String signature) {}

    record Failure(@NotBlank @Size(max = 100) String paymentId, @NotBlank @Size(max = 500) String reason) {}

    private static final Logger log = LoggerFactory.getLogger(RazorpayController.class);

    private final PaymentService payments;
    private final BookingService bookings;
    private final RazorpaySignatures signatures;

    RazorpayController(PaymentService payments, BookingService bookings, RazorpaySignatures signatures) {
        this.payments = payments;
        this.bookings = bookings;
        this.signatures = signatures;
    }

    @PostMapping("/api/bookings/{number}/payment")
    void succeeded(@PathVariable String number, @Valid @RequestBody Success in, @AuthenticationPrincipal AppUser user) {
        Booking b = bookings.ofCustomer(user.id(), number);
        if (!signatures.validPayment(b.providerOrderId(), in.paymentId(), in.signature())) {
            log.warn("Rejected a payment with a wrong signature for {}", number);
            throw ApiException.badRequest("We could not verify this payment. If money was taken, please contact us.");
        }
        payments.succeeded(b, in.paymentId(), null);
    }

    @PostMapping("/api/bookings/{number}/payment-failed")
    void failed(@PathVariable String number, @Valid @RequestBody Failure in, @AuthenticationPrincipal AppUser user) {
        Booking b = bookings.ofCustomer(user.id(), number);
        if (!b.paid()) {
            payments.failed(b, in.paymentId(), null, in.reason());
        }
    }
}
