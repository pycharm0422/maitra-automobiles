package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.booking.BookingService;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PaymentController {
    private final PaymentService payments;
    private final PaymentRepository history;
    private final BookingService bookings;

    PaymentController(PaymentService payments, PaymentRepository history, BookingService bookings) {
        this.payments = payments;
        this.history = history;
        this.bookings = bookings;
    }

    @PostMapping("/api/bookings/{number}/pay")
    PaymentService.Checkout start(@PathVariable String number, @AuthenticationPrincipal AppUser user) {
        return payments.start(bookings.ofCustomer(user.id(), number));
    }

    @GetMapping("/api/admin/payments")
    List<PaymentRepository.Payment> all() {
        return history.findAll();
    }
}
