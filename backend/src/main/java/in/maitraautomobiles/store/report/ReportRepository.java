package in.maitraautomobiles.store.report;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Read-only totals for the dashboard. "Today" and "this month" follow Indian time. */
@Repository
class ReportRepository {
    record Totals(long depositsToday, long depositsMonth, long openBookings, long needAttention, long newEnquiries,
                  long peopleWithCarts, long failedPaymentsMonth) {}

    record TopVehicle(String vehicleName, long bookings) {}

    record LowStock(long id, String vehicleName, int stock) {}

    record CartCount(long vehicleId, String vehicleName, int stock, long people, OffsetDateTime lastAdded) {}

    record Customer(long id, String email, String phone, String name, String role, long bookings, long depositsPaid, OffsetDateTime createdAt,
                    OffsetDateTime lastLoginAt) {}

    private final JdbcClient db;

    ReportRepository(JdbcClient db) {
        this.db = db;
    }

    /** Counts the money, bookings, enquiries and carts of today and this month. */
    Totals totals() {
        return db.sql("""
                with p as (
                  select status, amount, created_at at time zone 'Asia/Kolkata' as at,
                         now() at time zone 'Asia/Kolkata' as now from payments)
                select
                  (select coalesce(sum(amount), 0) from p where status = 'SUCCESS' and at::date = now::date)::bigint as deposits_today,
                  (select coalesce(sum(amount), 0) from p where status = 'SUCCESS' and date_trunc('month', at) = date_trunc('month', now))::bigint as deposits_month,
                  (select count(*) from bookings where status in ('CONFIRMED', 'READY')) as open_bookings,
                  (select count(*) from bookings where attention is not null) as need_attention,
                  (select count(*) from enquiries where status = 'NEW') as new_enquiries,
                  (select count(distinct user_id) from cart_items) as people_with_carts,
                  (select count(*) from p where status = 'FAILED' and date_trunc('month', at) = date_trunc('month', now)) as failed_payments_month""")
                .query(Totals.class).single();
    }

    /** Reads the five vehicles that are booked most. */
    List<TopVehicle> topVehicles() {
        return db.sql("""
                select i.vehicle_name, count(*) as bookings from booking_items i join bookings b on b.id = i.booking_id
                where b.paid_at is not null and b.status <> 'CANCELLED'
                group by i.vehicle_name order by 2 desc, 1 limit 5""").query(TopVehicle.class).list();
    }

    /** Reads up to ten vehicles of which one or none is left. */
    List<LowStock> lowStock() {
        return db.sql("""
                select id, brand || ' ' || name as vehicle_name, stock from vehicles
                where deleted_at is null and stock <= 1 order by stock, id limit 10""").query(LowStock.class).list();
    }

    /** Counts the people who have each vehicle in their cart. */
    List<CartCount> carts() {
        return db.sql("""
                select v.id as vehicle_id, v.brand || ' ' || v.name as vehicle_name, v.stock,
                       count(c.user_id) as people, max(c.added_at) as last_added
                from vehicles v left join cart_items c on c.vehicle_id = v.id
                where v.deleted_at is null group by v.id order by people desc, v.id""").query(CartCount.class).list();
    }

    /** Reads every account with its paid bookings and the money received. */
    List<Customer> customers() {
        return db.sql("""
                select u.id, u.email, u.phone, u.name, u.role, count(b.id) as bookings,
                       coalesce(sum(b.deposit_total), 0)::bigint as deposits_paid, u.created_at, u.last_login_at
                from users u left join bookings b on b.user_id = u.id and b.paid_at is not null
                group by u.id order by u.id desc""").query(Customer.class).list();
    }
}
