package in.maitraautomobiles.store;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The admin dashboard. SecurityConfig lets only admins reach /api/admin. */
@RestController
@RequestMapping("/api/admin")
class AdminApi {
    record StatusInput(@NotBlank(message = "Choose a status.") String status) {}

    record AdminBooking(String number, String status, String customerName, String email, String phone, String address,
                        String city, String state, String pincode, List<Bookings.Item> items, long priceTotal,
                        long depositTotal, String attention, OffsetDateTime createdAt, OffsetDateTime paidAt) {}

    record Payment(String paymentId, String bookingNumber, String customerName, String status, long amount,
                   String method, String error, OffsetDateTime createdAt) {}

    record Enquiry(long id, String vehicleName, String name, String phone, String email, String message, String status,
                   OffsetDateTime createdAt) {}

    record Customer(String email, String name, String role, long bookings, long depositsPaid, OffsetDateTime createdAt,
                    OffsetDateTime lastLoginAt) {}

    record CartCount(long vehicleId, String vehicleName, int stock, long people, OffsetDateTime lastAdded) {}

    record TopVehicle(String vehicleName, long bookings) {}

    record LowStock(long id, String vehicleName, int stock) {}

    private static final String IN_INDIA = "at time zone 'Asia/Kolkata'";

    private final JdbcClient db;
    private final Vehicles vehicles;
    private final Bookings bookings;

    AdminApi(JdbcClient db, Vehicles vehicles, Bookings bookings) {
        this.db = db;
        this.vehicles = vehicles;
        this.bookings = bookings;
    }

    @GetMapping("/overview")
    Map<String, Object> overview() {
        return Map.of(
                "depositsToday", number("select coalesce(sum(amount), 0) from payments where status = 'SUCCESS' and (created_at "
                        + IN_INDIA + ")::date = (now() " + IN_INDIA + ")::date"),
                "depositsMonth", number("select coalesce(sum(amount), 0) from payments where status = 'SUCCESS' and date_trunc('month', created_at "
                        + IN_INDIA + ") = date_trunc('month', now() " + IN_INDIA + ")"),
                "openBookings", number("select count(*) from bookings where status in ('CONFIRMED', 'READY')"),
                "needAttention", number("select count(*) from bookings where attention is not null"),
                "newEnquiries", number("select count(*) from enquiries where status = 'NEW'"),
                "peopleWithCarts", number("select count(distinct user_id) from cart_items"),
                "failedPaymentsMonth", number("select count(*) from payments where status = 'FAILED' and date_trunc('month', created_at "
                        + IN_INDIA + ") = date_trunc('month', now() " + IN_INDIA + ")"),
                "topVehicles", db.sql("""
                        select i.vehicle_name, count(*) as bookings from booking_items i join bookings b on b.id = i.booking_id
                        where b.paid_at is not null and b.status <> 'CANCELLED'
                        group by i.vehicle_name order by 2 desc, 1 limit 5""").query(TopVehicle.class).list(),
                "lowStock", db.sql("""
                        select id, brand || ' ' || name as vehicle_name, stock from vehicles
                        where deleted_at is null and stock <= 1 order by stock, id limit 10""").query(LowStock.class).list());
    }

    @PostMapping("/vehicles")
    Vehicles.Vehicle create(@Valid @RequestBody Vehicles.VehicleInput in) {
        return vehicles.create(in);
    }

    @PutMapping("/vehicles/{id}")
    Vehicles.Vehicle update(@PathVariable long id, @Valid @RequestBody Vehicles.VehicleInput in) {
        return vehicles.update(id, in);
    }

    @DeleteMapping("/vehicles/{id}")
    void delete(@PathVariable long id) {
        vehicles.delete(id);
    }

    @PostMapping("/vehicles/{id}/images")
    Vehicles.Vehicle addImage(@PathVariable long id, @RequestParam MultipartFile file) throws IOException {
        vehicles.addImage(id, file.getBytes());
        return vehicles.get(id);
    }

    @DeleteMapping("/vehicles/{id}/images/{imageId}")
    Vehicles.Vehicle deleteImage(@PathVariable long id, @PathVariable long imageId) {
        vehicles.deleteImage(id, imageId);
        return vehicles.get(id);
    }

    @GetMapping("/bookings")
    List<AdminBooking> bookings() {
        return bookings.all().stream().map(this::view).toList();
    }

    @PutMapping("/bookings/{number}/status")
    AdminBooking changeStatus(@PathVariable String number, @Valid @RequestBody StatusInput in) {
        return view(bookings.changeStatus(number, in.status()));
    }

    @DeleteMapping("/bookings/{number}/attention")
    AdminBooking clearAttention(@PathVariable String number) {
        bookings.clearAttention(number);
        return view(bookings.find(number, null));
    }

    @GetMapping("/payments")
    List<Payment> payments() {
        return db.sql("""
                select p.payment_id, b.number as booking_number, b.customer_name, p.status, p.amount, p.method, p.error,
                       p.created_at
                from payments p join bookings b on b.id = p.booking_id order by p.id desc""").query(Payment.class).list();
    }

    @GetMapping("/carts")
    List<CartCount> carts() {
        return db.sql("""
                select v.id as vehicle_id, v.brand || ' ' || v.name as vehicle_name, v.stock,
                       count(c.user_id) as people, max(c.added_at) as last_added
                from vehicles v left join cart_items c on c.vehicle_id = v.id
                where v.deleted_at is null group by v.id order by people desc, v.id""").query(CartCount.class).list();
    }

    @GetMapping("/enquiries")
    List<Enquiry> enquiries() {
        return db.sql("""
                select e.id, v.brand || ' ' || v.name as vehicle_name, e.name, e.phone, e.email, e.message, e.status,
                       e.created_at
                from enquiries e left join vehicles v on v.id = e.vehicle_id order by e.id desc""")
                .query(Enquiry.class).list();
    }

    @PutMapping("/enquiries/{id}/status")
    void enquiryStatus(@PathVariable long id, @Valid @RequestBody StatusInput in) {
        if (!List.of("NEW", "CONTACTED", "CLOSED").contains(in.status())) {
            throw ApiException.badRequest("Choose a valid status.");
        }
        if (db.sql("update enquiries set status = ? where id = ?").params(in.status(), id).update() == 0) {
            throw ApiException.notFound("This enquiry");
        }
    }

    @GetMapping("/customers")
    List<Customer> customers() {
        return db.sql("""
                select u.email, u.name, u.role, count(b.id) as bookings,
                       coalesce(sum(b.deposit_total), 0)::bigint as deposits_paid, u.created_at, u.last_login_at
                from users u left join bookings b on b.user_id = u.id and b.paid_at is not null
                group by u.id order by u.id desc""").query(Customer.class).list();
    }

    @GetMapping("/bookings.csv")
    ResponseEntity<byte[]> export() {
        Stream<List<Object>> header = Stream.of(List.of("Booking", "Status", "Created", "Paid", "Customer", "Email",
                "Phone", "Address", "City", "State", "PIN", "Vehicles", "Price", "Deposit", "Balance"));
        Stream<List<Object>> rows = bookings.all().stream().map(b -> List.of(b.number(), b.status(),
                date(b.createdAt()), date(b.paidAt()), b.customerName(), b.email(), b.phone(), b.address(), b.city(),
                b.state(), b.pincode(),
                bookings.items(b.id()).stream().map(Bookings.Item::vehicleName).collect(Collectors.joining("; ")),
                b.priceTotal(), b.depositTotal(), b.priceTotal() - b.depositTotal()));
        String csv = Stream.concat(header, rows)
                .map(r -> r.stream().map(AdminApi::csvCell).collect(Collectors.joining(",")))
                .collect(Collectors.joining("\r\n"));
        return ResponseEntity.ok().contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bookings.csv\"")
                // The leading mark makes Excel read Hindi and other scripts correctly.
                .body(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8));
    }

    /** Text starting with these signs would run as a formula in Excel, so it gets a leading apostrophe. */
    static String csvCell(Object value) {
        String s = value.toString();
        if (!(value instanceof Number) && !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String date(OffsetDateTime t) {
        return t == null ? "" : t.atZoneSameInstant(Bookings.INDIA).toLocalDateTime().withNano(0).toString().replace('T', ' ');
    }

    private long number(String sql) {
        return db.sql(sql).query(Long.class).single();
    }

    private AdminBooking view(Bookings.Row b) {
        return new AdminBooking(b.number(), b.status(), b.customerName(), b.email(), b.phone(), b.address(), b.city(),
                b.state(), b.pincode(), bookings.items(b.id()), b.priceTotal(), b.depositTotal(), b.attention(),
                b.createdAt(), b.paidAt());
    }
}
