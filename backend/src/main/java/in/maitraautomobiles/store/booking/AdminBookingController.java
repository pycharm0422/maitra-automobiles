package in.maitraautomobiles.store.booking;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
class AdminBookingController {
    record NewStatus(@NotNull(message = "Choose a status.") BookingStatus status) {}

    record AdminView(String number, BookingStatus status, String customerName, String email, String phone,
                     boolean atStore, String address, String city, String state, String pincode, List<BookingItem> items, long priceTotal,
                     long depositTotal, String attention, OffsetDateTime createdAt, OffsetDateTime paidAt) {}

    private final BookingService bookings;
    private final BookingCsv csv;

    AdminBookingController(BookingService bookings, BookingCsv csv) {
        this.bookings = bookings;
        this.csv = csv;
    }

    @GetMapping("/bookings")
    List<AdminView> all() {
        return bookings.all().stream().map(this::view).toList();
    }

    @PutMapping("/bookings/{number}/status")
    AdminView changeStatus(@PathVariable String number, @Valid @RequestBody NewStatus in) {
        return view(bookings.changeStatus(number, in.status()));
    }

    @DeleteMapping("/bookings/{number}/attention")
    AdminView clearAttention(@PathVariable String number) {
        bookings.clearAttention(number);
        return view(bookings.get(number));
    }

    @GetMapping("/bookings.csv")
    ResponseEntity<byte[]> export() {
        return ResponseEntity.ok().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bookings.csv\"")
                .body(csv.write(bookings.all()).getBytes(StandardCharsets.UTF_8));
    }

    private AdminView view(Booking b) {
        return new AdminView(b.number(), b.status(), b.customerName(), b.email(), b.phone(), b.atStore(), b.address(), b.city(),
                b.state(), b.pincode(), bookings.itemsOf(b), b.priceTotal(), b.depositTotal(), b.attention(),
                b.createdAt(), b.paidAt());
    }
}
