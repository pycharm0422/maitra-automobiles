package in.maitraautomobiles.store.report;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads what the daily report needs, and remembers which reports went out. */
@Repository
class DailyReportRepository {
    /** One vehicle that somebody paid for. The balance is still to be paid at the store. */
    record Sale(String vehicleName, String bookingNumber, String customerName, String phone, String email, long paid, long balance) {}

    /** An enquiry that nobody has answered yet. The vehicle is null when the person has not chosen one. */
    record Pending(String name, String phone, String email, String vehicleName, OffsetDateTime createdAt) {}

    private final JdbcClient db;

    DailyReportRepository(JdbcClient db) {
        this.db = db;
    }

    /** Says whether the report of this day went out. */
    boolean sent(LocalDate day) {
        return db.sql("select exists (select 1 from daily_reports where day = ?)").param(day).query(Boolean.class).single();
    }

    /** Gives the time of the last report, or one day before now when there was none. */
    OffsetDateTime lastSent(OffsetDateTime now) {
        return db.sql("select coalesce(max(sent_at), ?) from daily_reports").param(now.minusDays(1)).query(OffsetDateTime.class).single();
    }

    /** Stores that the report of this day goes out now. Returns false when another server was faster. */
    boolean claim(LocalDate day, OffsetDateTime now) {
        return db.sql("insert into daily_reports (day, sent_at) values (?, ?) on conflict (day) do nothing").params(day, now).update() == 1;
    }

    /** Reads the vehicles paid for after one time and up to another, oldest first. Cancelled bookings are left out. */
    List<Sale> sales(OffsetDateTime after, OffsetDateTime until) {
        return db.sql("""
                select i.vehicle_name, b.number as booking_number, b.customer_name, b.phone, coalesce(b.contact_email, u.email) as email,
                       i.deposit as paid, i.price - i.deposit as balance
                from bookings b join booking_items i on i.booking_id = b.id left join users u on u.id = b.user_id
                where b.paid_at > ? and b.paid_at <= ? and b.status <> 'CANCELLED' order by b.paid_at, b.id, i.vehicle_id""")
                .params(after, until).query(Sale.class).list();
    }

    /** Reads every enquiry that is still marked as new, oldest first. */
    List<Pending> pendingEnquiries() {
        return db.sql("""
                select e.name, e.phone, e.email, v.brand || ' ' || v.name as vehicle_name, e.created_at
                from enquiries e left join vehicles v on v.id = e.vehicle_id where e.status = 'NEW' order by e.id""")
                .query(Pending.class).list();
    }
}
