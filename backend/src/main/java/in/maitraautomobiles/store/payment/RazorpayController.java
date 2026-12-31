package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingService;
import in.maitraautomobiles.store.booking.PaymentRequests;
import in.maitraautomobiles.store.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** What the customer's browser reports after Razorpay's window closes. */
@RestController
@OnPaymentMode("razorpay")
class RazorpayController {
    record Success(@NotBlank @Size(max = 100) String paymentId, @NotBlank @Size(max = 200) String signature) {}

    record Failure(@NotBlank @Size(max = 100) String paymentId, @NotBlank @Size(max = 500) String reason) {}

    private static final Logger log = LoggerFactory.getLogger(RazorpayController.class);

    private final PaymentService payments;
    private final BookingService bookings;
    private final PaymentRequests requests;
    private final RazorpaySignatures signatures;

    RazorpayController(PaymentService payments, BookingService bookings, PaymentRequests requests,
                       RazorpaySignatures signatures) {
        this.payments = payments;
        this.bookings = bookings;
        this.requests = requests;
        this.signatures = signatures;
    }

    /**
     * Handles a payment that Razorpay's window reports for a logged-in customer. Calls BookingService.ofCustomer and
     * accept.
     */
    @PostMapping("/api/bookings/{number}/payment")
    void succeeded(@PathVariable String number, @Valid @RequestBody Success in, @AuthenticationPrincipal AppUser user) {
        accept(bookings.ofCustomer(user.id(), number), in);
    }

    /** Does the same for the page behind a QR code, which has no login. Calls PaymentRequests.byToken and accept. */
    @PostMapping("/api/pay/{token}/payment")
    void requestSucceeded(@PathVariable String token, @Valid @RequestBody Success in) {
        accept(requests.byToken(token), in);
    }

    /** Handles a failed try of a logged-in customer. Calls BookingService.ofCustomer and note. */
    @PostMapping("/api/bookings/{number}/payment-failed")
    void failed(@PathVariable String number, @Valid @RequestBody Failure in, @AuthenticationPrincipal AppUser user) {
        note(bookings.ofCustomer(user.id(), number), in);
    }

    /** Does the same for the page behind a QR code. Calls PaymentRequests.byToken and note. */
    @PostMapping("/api/pay/{token}/payment-failed")
    void requestFailed(@PathVariable String token, @Valid @RequestBody Failure in) {
        note(requests.byToken(token), in);
    }

    /**
     * Confirms the payment, but only when Razorpay's signature is right. Calls RazorpaySignatures.validPayment and
     * PaymentService.succeeded.
     */
    private void accept(Booking b, Success in) {
        if (!signatures.validPayment(b.providerOrderId(), in.paymentId(), in.signature())) {
            log.warn("Rejected a payment with a wrong signature for {}", b.number());
            throw ApiException.badRequest("We could not verify this payment. If money was taken, please contact us.");
        }
        payments.succeeded(b, in.paymentId(), null);
    }

    /** Records a failed try, unless the booking has been paid meanwhile. Calls PaymentService.failed. */
    private void note(Booking b, Failure in) {
        if (!b.paid()) {
            payments.failed(b, in.paymentId(), null, in.reason());
        }
    }
}
