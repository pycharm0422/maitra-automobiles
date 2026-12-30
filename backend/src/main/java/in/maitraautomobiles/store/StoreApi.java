package in.maitraautomobiles.store;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Everything the store pages call. Admin calls are in AdminApi. */
@RestController
@RequestMapping("/api")
class StoreApi {
    record EmailInput(@NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email.")
                      @Size(max = 254, message = "Enter a valid email.") String email) {}

    record CodeInput(@NotBlank(message = "Enter your email.") String email,
                     @NotNull(message = "Enter the 6-digit code.")
                     @Pattern(regexp = "\\d{6}", message = "Enter the 6-digit code.") String code) {}

    record EnquiryInput(Long vehicleId,
                        @NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name,
                        @NotBlank(message = "Enter your phone number.")
                        @Pattern(regexp = "^(\\+91[ -]?)?[6-9]\\d{4}[ -]?\\d{5}$", message = "Enter a 10-digit Indian mobile number.") String phone,
                        @Email(message = "Enter a valid email.") @Size(max = 254, message = "Enter a valid email.") String email,
                        @NotBlank(message = "Enter your question.") @Size(max = 2000, message = "The message is too long.") String message) {}

    record PaymentResult(@NotBlank @Size(max = 100) String paymentId, @NotBlank @Size(max = 200) String signature) {}

    record PaymentFailure(@NotBlank @Size(max = 100) String paymentId, @NotBlank @Size(max = 500) String reason) {}

    record DemoResult(boolean success) {}

    record Booking(String number, String status, List<Bookings.Item> items, long priceTotal, long depositTotal,
                   String customerName, String phone, String address, String city, String state, String pincode,
                   OffsetDateTime createdAt, OffsetDateTime paidAt, OffsetDateTime holdExpiresAt) {}

    private final AppProperties props;
    private final JdbcClient db;
    private final LoginService login;
    private final Vehicles vehicles;
    private final Bookings bookings;
    private final Payments payments;

    StoreApi(AppProperties props, JdbcClient db, LoginService login, Vehicles vehicles, Bookings bookings,
             Payments payments) {
        this.props = props;
        this.db = db;
        this.login = login;
        this.vehicles = vehicles;
        this.bookings = bookings;
        this.payments = payments;
    }

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/config")
    Map<String, Object> config() {
        return Map.of("business", props.business(), "googleLogin", props.google().enabled(),
                "demoPayments", props.payments().demo());
    }

    @GetMapping("/me")
    ResponseEntity<Map<String, Object>> me(@AuthenticationPrincipal AppUser user) {
        if (user == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(Map.of("email", user.email(), "name", user.name() == null ? "" : user.name(),
                "admin", user.admin()));
    }

    @PostMapping("/auth/code")
    void sendCode(@Valid @RequestBody EmailInput in, HttpServletRequest request) {
        login.sendCode(in.email(), request.getRemoteAddr());
    }

    @PostMapping("/auth/verify")
    void verify(@Valid @RequestBody CodeInput in, HttpServletRequest request, HttpServletResponse response) {
        login.openSession(login.verifyCode(in.email(), in.code()), request, response);
    }

    @GetMapping("/vehicles")
    List<Vehicles.Vehicle> vehicles() {
        return vehicles.all();
    }

    @GetMapping("/vehicles/{id}")
    Vehicles.Vehicle vehicle(@PathVariable long id) {
        return vehicles.get(id);
    }

    @GetMapping("/images/{id}")
    ResponseEntity<byte[]> image(@PathVariable long id) {
        Vehicles.Image image = vehicles.image(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable()).body(image.data());
    }

    @PostMapping("/enquiries")
    void enquire(@Valid @RequestBody EnquiryInput in, @AuthenticationPrincipal AppUser user, HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        Integer recent = db.sql("select count(*) from enquiries where ip = ? and created_at > now() - interval '1 hour'")
                .param(ip).query(Integer.class).single();
        if (recent >= 5) {
            throw ApiException.tooMany("You have sent several enquiries already. We will get back to you soon.");
        }
        if (in.vehicleId() != null) {
            vehicles.get(in.vehicleId());
        }
        db.sql("""
                insert into enquiries (vehicle_id, user_id, name, phone, email, message, ip)
                values (:vehicle, :user, :name, :phone, :email, :message, :ip)""")
                .param("vehicle", in.vehicleId(), java.sql.Types.BIGINT)
                .param("user", user == null ? null : user.id(), java.sql.Types.BIGINT)
                .param("name", in.name().trim()).param("phone", in.phone().trim())
                .param("email", in.email(), java.sql.Types.VARCHAR).param("message", in.message().trim())
                .param("ip", ip).update();
    }

    @GetMapping("/cart")
    List<Vehicles.Vehicle> cart(@AuthenticationPrincipal AppUser user) {
        return vehicles.inCart(user.id());
    }

    @PutMapping("/cart/{vehicleId}")
    List<Vehicles.Vehicle> addToCart(@PathVariable long vehicleId, @AuthenticationPrincipal AppUser user) {
        if (vehicles.get(vehicleId).stock() < 1) {
            throw ApiException.conflict("This vehicle is not available right now.");
        }
        db.sql("insert into cart_items (user_id, vehicle_id) values (?, ?) on conflict do nothing")
                .params(user.id(), vehicleId).update();
        return cart(user);
    }

    @DeleteMapping("/cart/{vehicleId}")
    List<Vehicles.Vehicle> removeFromCart(@PathVariable long vehicleId, @AuthenticationPrincipal AppUser user) {
        db.sql("delete from cart_items where user_id = ? and vehicle_id = ?").params(user.id(), vehicleId).update();
        return cart(user);
    }

    @GetMapping("/bookings")
    List<Booking> bookings(@AuthenticationPrincipal AppUser user) {
        return bookings.forUser(user.id()).stream().map(this::view).toList();
    }

    @GetMapping("/bookings/{number}")
    Booking booking(@PathVariable String number, @AuthenticationPrincipal AppUser user) {
        return view(bookings.find(number, user.id()));
    }

    @PostMapping("/bookings")
    Booking book(@Valid @RequestBody Bookings.Contact contact, @AuthenticationPrincipal AppUser user) {
        return view(bookings.createFromCart(user, contact));
    }

    @PostMapping("/bookings/{number}/pay")
    Payments.Checkout pay(@PathVariable String number, @AuthenticationPrincipal AppUser user) {
        return payments.start(number, user.id());
    }

    @PostMapping("/bookings/{number}/payment")
    void paymentDone(@PathVariable String number, @Valid @RequestBody PaymentResult in,
                     @AuthenticationPrincipal AppUser user) {
        payments.confirmFromBrowser(number, user.id(), in.paymentId(), in.signature());
    }

    @PostMapping("/bookings/{number}/payment-failed")
    void paymentFailed(@PathVariable String number, @Valid @RequestBody PaymentFailure in,
                       @AuthenticationPrincipal AppUser user) {
        payments.failedFromBrowser(number, user.id(), in.paymentId(), in.reason());
    }

    @PostMapping("/bookings/{number}/demo-payment")
    void demoPayment(@PathVariable String number, @RequestBody DemoResult in, @AuthenticationPrincipal AppUser user) {
        payments.demo(number, user.id(), in.success());
    }

    @PostMapping("/webhooks/razorpay")
    void webhook(@RequestBody byte[] body, @RequestHeader(name = "X-Razorpay-Signature", required = false) String signature) {
        payments.webhook(body, signature);
    }

    private Booking view(Bookings.Row b) {
        return new Booking(b.number(), b.status(), bookings.items(b.id()), b.priceTotal(), b.depositTotal(),
                b.customerName(), b.phone(), b.address(), b.city(), b.state(), b.pincode(), b.createdAt(), b.paidAt(),
                b.holdExpiresAt());
    }
}
