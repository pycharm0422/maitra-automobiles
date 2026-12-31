package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.AppProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.util.List;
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

    record SendInput(@NotNull(message = "Choose email or WhatsApp.") Channel via) {}

    /** The address is for WhatsApp, where the admin has to press Send. It is null when the message has already gone. */
    record Sent(String openToSend) {}

    private final PaymentRequests requests;
    private final BookingService bookings;
    private final RequestDelivery delivery;
    private final AppProperties props;

    AdminRequestController(PaymentRequests requests, BookingService bookings, RequestDelivery delivery, AppProperties props) {
        this.requests = requests;
        this.bookings = bookings;
        this.delivery = delivery;
        this.props = props;
    }

    /** Gives the latest payment requests to the dashboard. Calls PaymentRequests.all and view. */
    @GetMapping
    List<View> all() {
        return requests.all().stream().map(this::view).toList();
    }

    /** Gives one request. The page asks again and again, to see when it is paid. Calls PaymentRequests.get and view. */
    @GetMapping("/{number}")
    View one(@PathVariable String number) {
        return view(requests.get(number));
    }

    /** Makes a request from what the admin filled in. Calls PaymentRequests.create and view. */
    @PostMapping
    View create(@Valid @RequestBody RequestInput in) {
        return view(requests.create(in));
    }

    /**
     * Sends the link by email or WhatsApp. Calls RequestDelivery.send. The link uses the address at which the admin sees the
     * store, which the browser reports as the origin.
     */
    @PostMapping("/{number}/send")
    Sent send(@PathVariable String number, @Valid @RequestBody SendInput in,
              @RequestHeader(name = "Origin", required = false) String origin) {
        String store = origin != null && origin.startsWith("http") ? origin : props.baseUrl();
        return new Sent(delivery.send(requests.get(number), in.via(), store));
    }

    /** Cancels an unpaid request. Calls PaymentRequests.cancel and view. */
    @DeleteMapping("/{number}")
    View cancel(@PathVariable String number) {
        return view(requests.cancel(number));
    }

    /** Gives the name of the vehicle. A request always has exactly one. Calls BookingService.itemsOf. */
    private String vehicle(Booking b) {
        return bookings.itemsOf(b).getFirst().vehicleName();
    }

    /** Turns a booking into what the admin sees. Calls vehicle. */
    private View view(Booking b) {
        return new View(b.number(), b.status(), b.customerName(), b.phone(), b.email(), vehicle(b), b.depositTotal(), b.balance(),
                b.payMethod(), b.payToken(), b.createdAt(), b.holdExpiresAt(), b.paidAt());
    }
}
