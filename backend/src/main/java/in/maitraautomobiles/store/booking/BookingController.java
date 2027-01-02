package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.auth.AppUser;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
class BookingController {
    /** What the customer sees. Notes for the admin are left out. */
    record CustomerView(String number, BookingStatus status, List<BookingItem> items, long priceTotal, long depositTotal,
                        String customerName, String phone, boolean atStore, String address, String city, String state, String pincode,
                        OffsetDateTime createdAt, OffsetDateTime paidAt, OffsetDateTime holdExpiresAt) {}

    private final BookingService bookings;

    BookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    /** Gives the logged-in customer their own bookings. Calls BookingService.ofCustomer and view. */
    @GetMapping
    List<CustomerView> mine(@AuthenticationPrincipal AppUser user) {
        return bookings.ofCustomer(user.id()).stream().map(this::view).toList();
    }

    /** Gives the logged-in customer one of their bookings. Calls BookingService.ofCustomer and view. */
    @GetMapping("/{number}")
    CustomerView one(@PathVariable String number, @AuthenticationPrincipal AppUser user) {
        return view(bookings.ofCustomer(user.id(), number));
    }

    /**
     * Books what is in the customer's cart. The plan says whether they pay the deposit or the full price. Calls
     * BookingService.startFromCart and view.
     */
    @PostMapping
    CustomerView start(@Valid @RequestBody ContactDetails contact, @RequestParam(defaultValue = "DEPOSIT") PayPlan plan,
                       @AuthenticationPrincipal AppUser user) {
        return view(bookings.startFromCart(user.id(), contact, plan));
    }

    /** Turns a booking into what the customer sees. Calls BookingService.itemsOf. */
    private CustomerView view(Booking b) {
        return new CustomerView(b.number(), b.status(), bookings.itemsOf(b), b.priceTotal(), b.depositTotal(),
                b.customerName(), b.phone(), b.atStore(), b.address(), b.city(), b.state(), b.pincode(), b.createdAt(), b.paidAt(),
                b.holdExpiresAt());
    }
}
