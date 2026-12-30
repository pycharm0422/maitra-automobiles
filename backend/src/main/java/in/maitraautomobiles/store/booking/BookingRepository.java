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
            select b.id, b.number, b.user_id, u.email, b.customer_name, b.phone, b.at_store, b.address, b.city, b.state, b.pincode,
                   b.status, b.price_total, b.deposit_total, b.provider_order_id, b.stock_held, b.hold_expires_at,
                   b.attention, b.created_at, b.paid_at
            from bookings b join users u on u.id = b.user_id\s""";

    private final JdbcClient db;

    BookingRepository(JdbcClient db) {
        this.db = db;
    }

    List<Booking> findAll() {
        return db.sql(SELECT + "order by b.id desc").query(Booking.class).list();
    }

    List<Booking> findByUser(long userId) {
        return db.sql(SELECT + "where b.user_id = ? order by b.id desc").param(userId).query(Booking.class).list();
    }

    Optional<Booking> findByNumber(String number) {
        return db.sql(SELECT + "where b.number = ?").param(number).query(Booking.class).optional();
    }

    Optional<Booking> findByProviderOrder(String orderId) {
        return db.sql(SELECT + "where b.provider_order_id = ?").param(orderId).query(Booking.class).optional();
    }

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

    List<Long> lockUnpaidOf(long userId) {
        return db.sql("""
                select id from bookings where status = 'PENDING_PAYMENT' and user_id = ?
                order by id for no key update skip locked""").param(userId).query(Long.class).list();
    }

    long insert(long userId, ContactDetails c, List<Vehicle> vehicles) {
        long sequence = db.sql("select nextval('booking_number_seq')").query(Long.class).single();
        String number = "MA%d-%d".formatted(ZonedDateTime.now(IndiaTime.ZONE).getYear() % 100, sequence);
        long id = db.sql("""
                insert into bookings (number, user_id, customer_name, phone, at_store, address, city, state, pincode,
                                      price_total, deposit_total)
                values (:number, :user, :name, :phone, :atStore, :address, :city, :state, :pincode, :price, :deposit)
                returning id""")
                .param("number", number).param("user", userId).param("name", c.name().trim())
                .param("phone", Phone.local(c.phone())).param("atStore", c.atStore())
                .param("address", c.address(), Types.VARCHAR).param("city", c.city(), Types.VARCHAR)
                .param("state", c.state(), Types.VARCHAR).param("pincode", c.pincode(), Types.VARCHAR)
                .param("price", vehicles.stream().mapToLong(Vehicle::price).sum())
                .param("deposit", vehicles.stream().mapToLong(Vehicle::deposit).sum())
                .query(Long.class).single();
        for (Vehicle v : vehicles) {
            db.sql("insert into booking_items (booking_id, vehicle_id, vehicle_name, price, deposit) values (?, ?, ?, ?, ?)")
                    .params(id, v.id(), v.fullName(), v.price(), v.deposit()).update();
        }
        return id;
    }

    /** Marks the vehicles as held for this booking and restarts its 30 minutes. */
    void startHold(long id) {
        db.sql("""
                update bookings set status = 'PENDING_PAYMENT', stock_held = true,
                  hold_expires_at = now() + interval '30 minutes' where id = ?""").param(id).update();
    }

    void close(long id, BookingStatus status) {
        db.sql("update bookings set status = ?, stock_held = false, hold_expires_at = null where id = ?")
                .params(status.name(), id).update();
    }

    void confirm(long id, boolean stockHeld, String attention) {
        db.sql("""
                update bookings set status = 'CONFIRMED', paid_at = now(), hold_expires_at = null, stock_held = ?,
                  attention = ? where id = ?""")
                .param(1, stockHeld).param(2, attention, Types.VARCHAR).param(3, id).update();
    }

    void changeStatus(long id, BookingStatus status) {
        db.sql("update bookings set status = ? where id = ?").params(status.name(), id).update();
    }

    void setAttention(long id, String attention) {
        db.sql("update bookings set attention = ? where id = ?")
                .param(1, attention, Types.VARCHAR).param(2, id).update();
    }

    void setProviderOrder(long id, String orderId) {
        db.sql("update bookings set provider_order_id = ? where id = ?").params(orderId, id).update();
    }
}
