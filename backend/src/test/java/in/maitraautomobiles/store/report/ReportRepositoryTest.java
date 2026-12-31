package in.maitraautomobiles.store.report;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** ReportRepository and ReportController against a real PostgreSQL. */
class ReportRepositoryTest extends DatabaseTest {
    @Autowired ReportController reports;

    /** Adds a booking of one vehicle with a payment, and gives its id. */
    private long booking(long user, long vehicle, String status, boolean paid) {
        long id = db.sql("""
                insert into bookings (number, user_id, customer_name, phone, at_store, price_total, deposit_total, status, paid_at)
                values (gen_random_uuid()::text, ?, 'Asha', '9876543210', true, 105000, 5000, ?, case when ? then now() end) returning id""")
                .params(user, status, paid).query(Long.class).single();
        db.sql("insert into booking_items (booking_id, vehicle_id, vehicle_name, price, deposit) select ?, id, brand || ' ' || name, price, deposit from vehicles where id = ?")
                .params(id, vehicle).update();
        db.sql("insert into payments (booking_id, payment_id, status, amount) values (?, gen_random_uuid()::text, ?, 5000)")
                .params(id, paid ? "SUCCESS" : "FAILED").update();
        return id;
    }

    @Test
    void anEmptyStoreHasZeros() {
        assertThat(reports.overview().totals()).isEqualTo(new ReportRepository.Totals(0, 0, 0, 0, 0, 0, 0));
        assertThat(reports.overview().topVehicles()).isEmpty();
        assertThat(reports.customers()).isEmpty();
    }

    @Test
    void theNumbersCountOnlyWhatTheyShould() {
        long asha = addUser("asha@example.com", null);
        long ravi = addUser("ravi@example.com", null);
        long a = addVehicle("A", 5);
        long b = addVehicle("B", 0);
        booking(asha, a, "CONFIRMED", true);
        long flagged = booking(asha, a, "DELIVERED", true);
        booking(asha, b, "CANCELLED", true);
        booking(ravi, b, "EXPIRED", false);
        change("update bookings set attention = 'x' where id = " + flagged);
        // Paid 40 days ago, so neither today nor this month.
        change("update payments set created_at = now() - interval '40 days' where booking_id = " + flagged);
        change("insert into cart_items (user_id, vehicle_id) values (%1$d, %2$d), (%1$d, %3$d)".formatted(ravi, a, b));

        var overview = reports.overview();
        assertThat(overview.totals()).isEqualTo(new ReportRepository.Totals(10000, 10000, 1, 1, 0, 1, 1));
        assertThat(overview.topVehicles()).containsExactly(new ReportRepository.TopVehicle("Ola A", 2));
        assertThat(overview.lowStock()).containsExactly(new ReportRepository.LowStock(b, "Ola B", 0));
        assertThat(reports.carts()).extracting(c -> c.vehicleName() + " " + c.people()).containsExactly("Ola A 1", "Ola B 1");
        assertThat(reports.customers()).extracting(c -> c.email() + " " + c.bookings() + " " + c.depositsPaid())
                .containsExactly("ravi@example.com 0 0", "asha@example.com 3 15000");
    }

    @Test
    void todayStartsAtMidnightInIndia() {
        booking(addUser("asha@example.com", null), addVehicle("A", 5), "CONFIRMED", true);
        String midnight = "date_trunc('day', now() at time zone 'Asia/Kolkata') at time zone 'Asia/Kolkata'";
        change("update payments set created_at = " + midnight);
        assertThat(reports.overview().totals().depositsToday()).isEqualTo(5000);
        change("update payments set created_at = " + midnight + " - interval '1 second'");
        assertThat(reports.overview().totals().depositsToday()).isZero();
    }
}
