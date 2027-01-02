package in.maitraautomobiles.store.payment;

import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PaymentRepository {
    record Payment(String paymentId, String bookingNumber, String customerName, String status, long amount,
                   String method, String error, OffsetDateTime createdAt) {}

    private final JdbcClient db;

    PaymentRepository(JdbcClient db) {
        this.db = db;
    }

    /** Reads every payment with its booking, newest first. */
    List<Payment> findAll() {
        return db.sql("""
                select p.payment_id, b.number as booking_number, b.customer_name, p.status, p.amount, p.method, p.error,
                       p.created_at
                from payments p join bookings b on b.id = p.booking_id order by p.id desc""").query(Payment.class).list();
    }

    /** Returns true the first time a payment is reported. Later reports only fill in the method if it was missing. */
    boolean addSuccess(long bookingId, String paymentId, long amount, String method) {
        return db.sql("""
                insert into payments (booking_id, payment_id, status, amount, method) values (?, ?, 'SUCCESS', ?, ?)
                on conflict (payment_id, status) do update set method = coalesce(payments.method, excluded.method)
                returning xmax = 0""")
                .param(1, bookingId).param(2, paymentId).param(3, amount).param(4, method, Types.VARCHAR)
                .query(Boolean.class).single();
    }

    /**
     * Stores a failed payment. A repeat of the same report changes nothing. Returns true only for the first failed
     * payment of a booking.
     */
    boolean addFailure(long bookingId, String paymentId, long amount, String method, String error) {
        return db.sql("""
                with added as (
                  insert into payments (booking_id, payment_id, status, amount, method, error)
                  values (?, ?, 'FAILED', ?, ?, ?) on conflict (payment_id, status) do nothing returning id)
                select exists (select 1 from added)
                   and not exists (select 1 from payments where booking_id = ? and status = 'FAILED')""")
                .param(1, bookingId).param(2, paymentId).param(3, amount).param(4, method, Types.VARCHAR)
                .param(5, error).param(6, bookingId).query(Boolean.class).single();
    }
}
