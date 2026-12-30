package in.maitraautomobiles.store;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bookings and their vehicles. Starting a booking takes each vehicle out of stock for 30 minutes, so two people
 * cannot pay for the last one. The hold ends when the booking is paid or the time runs out.
 */
@Service
class Bookings {
    static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    static final String HOLD = "30 minutes";

    record Contact(
            @NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name,
            @NotBlank(message = "Enter your phone number.")
            @Pattern(regexp = "^(\\+91[ -]?)?[6-9]\\d{4}[ -]?\\d{5}$", message = "Enter a 10-digit Indian mobile number.") String phone,
            @NotBlank(message = "Enter your address.") @Size(max = 500, message = "The address is too long.") String address,
            @NotBlank(message = "Enter your city.") @Size(max = 80, message = "The city is too long.") String city,
            @NotBlank(message = "Enter your state.") @Size(max = 80, message = "The state is too long.") String state,
            @NotBlank(message = "Enter your PIN code.")
            @Pattern(regexp = "^[1-9]\\d{5}$", message = "Enter a 6-digit PIN code.") String pincode) {}

    record Item(long vehicleId, String vehicleName, long price, long deposit) {}

    record Row(long id, String number, long userId, String email, String customerName, String phone, String address,
               String city, String state, String pincode, String status, long priceTotal, long depositTotal,
               String providerOrderId, boolean stockHeld, OffsetDateTime holdExpiresAt, String attention,
               OffsetDateTime createdAt, OffsetDateTime paidAt) {}

    private static final String SELECT = """
            select b.id, b.number, b.user_id, u.email, b.customer_name, b.phone, b.address, b.city, b.state, b.pincode,
                   b.status, b.price_total, b.deposit_total, b.provider_order_id, b.stock_held, b.hold_expires_at,
                   b.attention, b.created_at, b.paid_at
            from bookings b join users u on u.id = b.user_id\s""";

    private final JdbcClient db;
    private final Vehicles vehicles;

    Bookings(JdbcClient db, Vehicles vehicles) {
        this.db = db;
        this.vehicles = vehicles;
    }

    List<Row> forUser(long userId) {
        return db.sql(SELECT + "where b.user_id = ? order by b.id desc").param(userId).query(Row.class).list();
    }

    List<Row> all() {
        return db.sql(SELECT + "order by b.id desc").query(Row.class).list();
    }

    /** With userId, only that customer's own booking is found. Null is for admins and Razorpay. */
    Row find(String number, Long userId) {
        Row row = db.sql(SELECT + "where b.number = ?").param(number).query(Row.class).optional().orElse(null);
        if (row == null || (userId != null && row.userId() != userId)) {
            throw ApiException.notFound("This booking");
        }
        return row;
    }

    List<Item> items(long bookingId) {
        return db.sql("select vehicle_id, vehicle_name, price, deposit from booking_items where booking_id = ? order by vehicle_id")
                .param(bookingId).query(Item.class).list();
    }

    @Transactional
    Row createFromCart(AppUser user, Contact contact) {
        expire("status = 'PENDING_PAYMENT' and hold_expires_at < now()");
        // Checking out again replaces the customer's earlier unpaid booking, so it does not hold a second vehicle.
        expire("status = 'PENDING_PAYMENT' and user_id = " + user.id());

        var cart = vehicles.inCart(user.id());
        if (cart.isEmpty()) {
            throw ApiException.badRequest("Your cart is empty.");
        }
        String number = "MA%d-%d".formatted(ZonedDateTime.now(INDIA).getYear() % 100,
                db.sql("select nextval('booking_number_seq')").query(Long.class).single());
        long id = db.sql("""
                insert into bookings (number, user_id, customer_name, phone, address, city, state, pincode,
                                      price_total, deposit_total)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) returning id""")
                .params(number, user.id(), contact.name().trim(), contact.phone().trim(), contact.address().trim(),
                        contact.city().trim(), contact.state().trim(), contact.pincode().trim(),
                        cart.stream().mapToLong(Vehicles.Vehicle::price).sum(),
                        cart.stream().mapToLong(Vehicles.Vehicle::deposit).sum())
                .query(Long.class).single();
        for (var v : cart) {
            db.sql("insert into booking_items (booking_id, vehicle_id, vehicle_name, price, deposit) values (?, ?, ?, ?, ?)")
                    .params(id, v.id(), v.brand() + " " + v.name(), v.price(), v.deposit()).update();
        }
        holdStock(id);
        db.sql("update users set name = coalesce(name, ?) where id = ?").params(contact.name().trim(), user.id()).update();
        return find(number, user.id());
    }

    /** Gets a booking ready for a payment attempt, taking its vehicles again if the hold ran out. */
    @Transactional
    Row prepareForPayment(String number, long userId) {
        Row b = lock(find(number, userId).id());
        if (!b.status().equals("PENDING_PAYMENT") && !b.status().equals("EXPIRED")) {
            throw ApiException.conflict("This booking is already paid or closed.");
        }
        if (!b.stockHeld()) {
            holdStock(b.id());
        }
        db.sql("update bookings set status = 'PENDING_PAYMENT', hold_expires_at = now() + interval '" + HOLD + "' where id = ?")
                .param(b.id()).update();
        return lock(b.id());
    }

    void saveProviderOrder(long bookingId, String orderId) {
        db.sql("update bookings set provider_order_id = ? where id = ?").params(orderId, bookingId).update();
    }

    Row byProviderOrder(String orderId) {
        return db.sql(SELECT + "where b.provider_order_id = ?").param(orderId).query(Row.class).optional().orElse(null);
    }

    /**
     * Records a payment that has already been checked with Razorpay's signature. The browser and Razorpay both report
     * each payment, so a repeat changes nothing. Returns true only when this call confirmed the booking.
     */
    @Transactional
    boolean markPaid(long bookingId, String paymentId, String method) {
        Row b = lock(bookingId);
        int added = db.sql("""
                insert into payments (booking_id, payment_id, status, amount, method) values (?, ?, 'SUCCESS', ?, ?)
                on conflict (payment_id, status) do update set method = coalesce(payments.method, excluded.method)
                returning (xmax = 0)::int""")
                .param(1, b.id()).param(2, paymentId).param(3, b.depositTotal()).param(4, method, java.sql.Types.VARCHAR)
                .query(Integer.class).single();
        if (added == 0) {
            return false;
        }
        if (b.paidAt() != null) {
            db.sql("update bookings set attention = ? where id = ?")
                    .params("Paid twice. Refund payment " + paymentId + " in Razorpay.", b.id()).update();
            return false;
        }
        String attention = null;
        boolean held = b.stockHeld();
        if (!held) {
            // The customer paid after the hold ran out. Take the vehicles again if they are still there.
            held = tryTakeStock(b.id());
            if (!held) {
                attention = "Paid after the hold ended and a vehicle is no longer in stock. Call the customer, or refund in Razorpay.";
            }
        }
        db.sql("""
                update bookings set status = 'CONFIRMED', paid_at = now(), stock_held = ?, hold_expires_at = null,
                  attention = ? where id = ?""")
                .param(1, held).param(2, attention, java.sql.Types.VARCHAR).param(3, b.id()).update();
        db.sql("""
                delete from cart_items where user_id = ?
                  and vehicle_id in (select vehicle_id from booking_items where booking_id = ?)""")
                .params(b.userId(), b.id()).update();
        return true;
    }

    /** Keeps a record of a failed try. The vehicles stay held, so the customer can try again. */
    void markFailed(long bookingId, String paymentId, String method, String error) {
        db.sql("""
                insert into payments (booking_id, payment_id, status, amount, method, error)
                select id, ?, 'FAILED', deposit_total, ?, ? from bookings where id = ?
                on conflict (payment_id, status) do nothing""")
                .param(1, paymentId).param(2, method, java.sql.Types.VARCHAR).param(3, error).param(4, bookingId).update();
    }

    @Transactional
    Row changeStatus(String number, String status) {
        Row b = lock(find(number, null).id());
        if (!List.of("CONFIRMED", "READY", "DELIVERED").contains(b.status())) {
            throw ApiException.conflict("Only a paid booking that is still open can be changed.");
        }
        if (!List.of("CONFIRMED", "READY", "DELIVERED", "CANCELLED").contains(status)) {
            throw ApiException.badRequest("Choose a valid status.");
        }
        if (status.equals("CANCELLED") && b.stockHeld()) {
            returnStock(b.id());
        }
        db.sql("update bookings set status = ? where id = ?").params(status, b.id()).update();
        return find(number, null);
    }

    void clearAttention(String number) {
        db.sql("update bookings set attention = null where number = ?").param(number).update();
    }

    @Scheduled(fixedDelayString = "PT5M", initialDelayString = "PT1M")
    @Transactional
    public void releaseExpiredHolds() {
        expire("status = 'PENDING_PAYMENT' and hold_expires_at < now()");
    }

    private void expire(String where) {
        List<Long> ids = db.sql("select id from bookings where " + where + " order by id for update skip locked")
                .query(Long.class).list();
        for (long id : ids) {
            if (lock(id).stockHeld()) {
                returnStock(id);
            }
            db.sql("update bookings set status = 'EXPIRED', hold_expires_at = null where id = ?").param(id).update();
        }
    }

    private Row lock(long id) {
        db.sql("select id from bookings where id = ? for update").param(id).query(Long.class).single();
        return db.sql(SELECT + "where b.id = ?").param(id).query(Row.class).single();
    }

    private void holdStock(long bookingId) {
        if (!tryTakeStock(bookingId)) {
            throw ApiException.conflict("A vehicle in this booking has just been booked by someone else. Please remove it from your cart, or send us an enquiry.");
        }
        db.sql("update bookings set stock_held = true, hold_expires_at = now() + interval '" + HOLD + "' where id = ?")
                .param(bookingId).update();
    }

    /** Takes one of every vehicle in the booking, or none of them. */
    private boolean tryTakeStock(long bookingId) {
        // Locking in id order keeps two overlapping bookings from blocking each other. "No key update" matters too:
        // booking_items rows already share-lock their vehicles, and a full update lock would deadlock against that.
        List<Integer> stock = db.sql("""
                select case when v.deleted_at is null then v.stock else 0 end from vehicles v
                where v.id in (select vehicle_id from booking_items where booking_id = ?)
                order by v.id for no key update""").param(bookingId).query(Integer.class).list();
        if (stock.stream().anyMatch(s -> s < 1)) {
            return false;
        }
        changeStock(bookingId, -1);
        return true;
    }

    private void returnStock(long bookingId) {
        db.sql("""
                select id from vehicles where id in (select vehicle_id from booking_items where booking_id = ?)
                order by id for no key update""").param(bookingId).query(Long.class).list();
        changeStock(bookingId, 1);
        db.sql("update bookings set stock_held = false where id = ?").param(bookingId).update();
    }

    private void changeStock(long bookingId, int by) {
        db.sql("update vehicles set stock = stock + ? where id in (select vehicle_id from booking_items where booking_id = ?)")
                .params(by, bookingId).update();
    }
}
