package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import jakarta.validation.Valid;
import java.time.OffsetDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets an admin book for a customer and ask them to pay. */
@RestController
@RequestMapping("/api/admin/requests")
class AdminRequestController {
    record View(String number, BookingStatus status, String customerName, String phone, String email, String vehicle,
                long amount, long balance, PayMethod payMethod, String payToken, OffsetDateTime createdAt,
                OffsetDateTime holdExpiresAt, OffsetDateTime paidAt) {}

    private static final Logger log = LoggerFactory.getLogger(AdminRequestController.class);

    private final PaymentRequests requests;
    private final BookingService bookings;
    private final RequestEmails emails;
    private final AppProperties props;

    AdminRequestController(PaymentRequests requests, BookingService bookings, RequestEmails emails, AppProperties props) {
        this.requests = requests;
        this.bookings = bookings;
        this.emails = emails;
        this.props = props;
    }

    @GetMapping
    List<View> all() {
        return requests.all().stream().map(this::view).toList();
    }

    @GetMapping("/{number}")
    View one(@PathVariable String number) {
        return view(requests.get(number));
    }

    @PostMapping
    View create(@Valid @RequestBody RequestInput in) {
        return view(requests.create(in));
    }

    /** The link uses the address at which the admin sees the store. The browser reports it as the origin. */
    @PostMapping("/{number}/email")
    void email(@PathVariable String number, @RequestHeader(name = "Origin", required = false) String origin) {
        Booking b = requests.get(number);
        if (b.email() == null) {
            throw ApiException.badRequest("This request has no email.");
        }
        if (!b.status().canBePaid()) {
            throw ApiException.conflict("This request is already paid or closed.");
        }
        try {
            emails.send(b, vehicle(b), origin != null && origin.startsWith("http") ? origin : props.baseUrl());
        } catch (RuntimeException e) {
            log.error("Could not send the payment request {}", number, e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "The email could not be sent. Check the Gmail account in Settings, or use WhatsApp.");
        }
    }

    @DeleteMapping("/{number}")
    View cancel(@PathVariable String number) {
        return view(requests.cancel(number));
    }

    private String vehicle(Booking b) {
        return bookings.itemsOf(b).getFirst().vehicleName();
    }

    private View view(Booking b) {
        return new View(b.number(), b.status(), b.customerName(), b.phone(), b.email(), vehicle(b), b.depositTotal(), b.balance(),
                b.payMethod(), b.payToken(), b.createdAt(), b.holdExpiresAt(), b.paidAt());
    }
}
