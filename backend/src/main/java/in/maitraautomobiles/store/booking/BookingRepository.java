package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.IndiaTime;
import in.maitraautomobiles.store.common.Phone;
import in.maitraautomobiles.store.vehicle.Vehicle;
import java.sql.Types;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class BookingRepository {
    private static final String SELECT = """
            select b.id, b.number, b.user_id, coalesce(b.contact_email, u.email) as email, b.customer_name, b.phone, b.at_store, b.address, b.city, b.state, b.pincode,
                   b.status, b.price_total, b.deposit_total, b.provider_order_id, b.stock_held, b.hold_expires_at,
                   b.attention, b.created_at, b.paid_at, b.pay_token, b.login_token, b.pay_method
            from bookings b left join users u on u.id = b.user_id\s""";

    private final JdbcClient db;

    BookingRepository(JdbcClient db) {
        this.db = db;
    }

    /** Reads every booking, newest first. */
    List<Booking> findAll() {
        return db.sql(SELECT + "order by b.id desc").query(Booking.class).list();
    }

    /** Reads the bookings of one customer, newest first. */
    List<Booking> findByUser(long userId) {
        return db.sql(SELECT + "where b.user_id = ? order by b.id desc").param(userId).query(Booking.class).list();
    }

    /** Reads the booking with this number. Empty when there is none. */
    Optional<Booking> findByNumber(String number) {
        return db.sql(SELECT + "where b.number = ?").param(number).query(Booking.class).optional();
    }

    /** Reads the booking of a payment company's order. */
    Optional<Booking> findByProviderOrder(String orderId) {
        return db.sql(SELECT + "where b.provider_order_id = ?").param(orderId).query(Booking.class).optional();
    }

    /** Reads the latest 200 bookings that an admin made for a customer. */
    List<Booking> findRequests() {
        return db.sql(SELECT + "where b.pay_token is not null order by b.id desc limit 200").query(Booking.class).list();
    }

    /** Reads the booking behind a QR code. */
    Optional<Booking> findByPayToken(String token) {
        return db.sql(SELECT + "where b.pay_token = ?").param(token).query(Booking.class).optional();
    }

    /** Reads the booking behind a link that was sent to the customer. */
    Optional<Booking> findByLoginToken(String token) {
        return db.sql(SELECT + "where b.login_token = ?").param(token).query(Booking.class).optional();
    }

    /** Reads the vehicles of a booking, with the prices of the day it was made. */
    List<BookingItem> findItems(long bookingId) {
        return db.sql("select vehicle_id, vehicle_name, price, deposit from booking_items where booking_id = ? order by vehicle_id")
                .param(bookingId).query(BookingItem.class).list();
    }

    /**
     * Reads a booking that nobody else can change until this transaction ends. "No key update" lets new payments keep
     * pointing at the booking meanwhile. A full lock would deadlock when two payments arrive together.
     */
    Booking lock(long id) {
        db.sql("select id from bookings where id = ? for no key update").param(id).query(Long.class).single();
        return db.sql(SELECT + "where b.id = ?").param(id).query(Booking.class).single();
    }

    /** Unpaid bookings whose time has run out, skipping any that are being paid for right now. */
    List<Long> lockOverdue() {
        return db.sql("""
                select id from bookings where status = 'PENDING_PAYMENT' and hold_expires_at < now()
                order by id for no key update skip locked""").query(Long.class).list();
    }

    /** The customer's own unpaid bookings. One that an admin made for them stays, because it is not from the cart. */
    List<Long> lockUnpaidOf(long userId) {
        return db.sql("""
                select id from bookings where status = 'PENDING_PAYMENT' and user_id = ? and pay_token is null
                order by id for no key update skip locked""").param(userId).query(Long.class).list();
    }

    /**
     * Stores a booking from a customer's cart with its vehicles. The plan decides what is paid online for each.
     * Returns its id. Calls nextNumber, Phone.local, PayPlan.amountFor and addItem.
     */
    long insert(long userId, ContactDetails c, PayPlan plan, List<Vehicle> vehicles) {
        long id = db.sql("""
                insert into bookings (number, user_id, customer_name, phone, at_store, address, city, state, pincode,
                                      price_total, deposit_total)
                values (:number, :user, :name, :phone, :atStore, :address, :city, :state, :pincode, :price, :deposit)
                returning id""")
                .param("number", nextNumber()).param("user", userId).param("name", c.name().trim())
                .param("phone", Phone.local(c.phone())).param("atStore", c.atStore())
                .param("address", c.address(), Types.VARCHAR).param("city", c.city(), Types.VARCHAR)
                .param("state", c.state(), Types.VARCHAR).param("pincode", c.pincode(), Types.VARCHAR)
                .param("price", vehicles.stream().mapToLong(Vehicle::price).sum())
                .param("deposit", vehicles.stream().mapToLong(plan::amountFor).sum())
                .query(Long.class).single();
        vehicles.forEach(v -> addItem(id, v, plan.amountFor(v)));
        return id;
    }

    /**
     * The customer collects the vehicle at the store, and pays the amount that the admin chose. Calls nextNumber,
     * Phone.local and addItem.
     */
    long insertRequest(RequestInput in, String payToken, String loginToken, Vehicle vehicle) {
        long id = db.sql("""
                insert into bookings (number, customer_name, phone, contact_email, at_store, price_total, deposit_total,
                                      pay_token, login_token, pay_method)
                values (:number, :name, :phone, :email, true, :price, :amount, :token, :loginToken, :method) returning id""")
                .param("number", nextNumber()).param("name", in.name().trim()).param("phone", Phone.local(in.phone()))
                .param("email", in.email(), Types.VARCHAR).param("price", vehicle.price()).param("amount", in.amount())
                .param("token", payToken).param("loginToken", loginToken).param("method", in.payMethod().name())
                .query(Long.class).single();
        addItem(id, vehicle, in.amount());
        return id;
    }

    /** Makes the next booking number, such as MA26-1015, from the year and a counter in the database. */
    private String nextNumber() {
        long sequence = db.sql("select nextval('booking_number_seq')").query(Long.class).single();
        return "MA%d-%d".formatted(ZonedDateTime.now(IndiaTime.ZONE).getYear() % 100, sequence);
    }

    /** Stores one vehicle of a booking, with its price and what is paid for it now. */
    private void addItem(long bookingId, Vehicle v, long deposit) {
        db.sql("insert into booking_items (booking_id, vehicle_id, vehicle_name, price, deposit) values (?, ?, ?, ?, ?)")
                .params(bookingId, v.id(), v.fullName(), v.price(), deposit).update();
    }

    /** Puts the booking in a customer's account. */
    void setUser(long id, long userId) {
        db.sql("update bookings set user_id = ? where id = ?").params(userId, id).update();
    }

    /** Keeps the vehicle for this booking until 24 hours from now. */
    void holdForADay(long id) {
        db.sql("update bookings set hold_expires_at = now() + interval '24 hours' where id = ?").param(id).update();
    }

    /** Marks the vehicles as held for this booking for at least 30 more minutes. */
    void startHold(long id) {
        db.sql("""
                update bookings set status = 'PENDING_PAYMENT', stock_held = true,
                  hold_expires_at = greatest(hold_expires_at, now() + interval '30 minutes') where id = ?""").param(id).update();
    }

    /** Ends a booking that no longer holds a vehicle, as expired or cancelled. */
    void close(long id, BookingStatus status) {
        db.sql("update bookings set status = ?, stock_held = false, hold_expires_at = null where id = ?")
                .params(status.name(), id).update();
    }

    /** Marks a booking as paid. The attention text is for the admin, and is null when all is well. */
    void confirm(long id, boolean stockHeld, String attention) {
        db.sql("""
                update bookings set status = 'CONFIRMED', paid_at = now(), hold_expires_at = null, stock_held = ?,
                  attention = ? where id = ?""")
                .param(1, stockHeld).param(2, attention, Types.VARCHAR).param(3, id).update();
    }

    /** Stores the next step of a booking. */
    void changeStatus(long id, BookingStatus status) {
        db.sql("update bookings set status = ? where id = ?").params(status.name(), id).update();
    }

    /** Stores a warning for the admin, or removes it when the text is null. */
    void setAttention(long id, String attention) {
        db.sql("update bookings set attention = ? where id = ?")
                .param(1, attention, Types.VARCHAR).param(2, id).update();
    }

    /**
     * Stores the payment company's order in place of the earlier one, which is null at first. Changes nothing if
     * somebody else stored another order meanwhile. Returns the order that the booking has now.
     */
    String setProviderOrder(long id, String earlier, String orderId) {
        db.sql("update bookings set provider_order_id = ? where id = ? and provider_order_id is not distinct from ?")
                .param(1, orderId).param(2, id).param(3, earlier, Types.VARCHAR).update();
        return db.sql("select provider_order_id from bookings where id = ?").param(id).query(String.class).single();
    }
}
