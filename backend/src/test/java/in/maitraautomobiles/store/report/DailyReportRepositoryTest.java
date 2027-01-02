package in.maitraautomobiles.store.report;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class DailyReportRepositoryTest extends DatabaseTest {
    private static final OffsetDateTime NINE = OffsetDateTime.parse("2027-01-02T09:00:00+05:30");
    private static final LocalDate DAY = LocalDate.of(2027, 1, 2);

    @Autowired DailyReportRepository reports;

    /** Adds a booking of one vehicle, paid at this time. */
    private void booking(long user, long vehicle, String number, String status, long online, OffsetDateTime paidAt) {
        long id = db.sql("""
                insert into bookings (number, user_id, customer_name, phone, at_store, price_total, deposit_total, status, paid_at)
                values (?, ?, 'Asha', '9876543210', true, 105000, ?, ?, ?) returning id""")
                .param(1, number).param(2, user).param(3, online).param(4, status).param(5, paidAt, Types.TIMESTAMP_WITH_TIMEZONE)
                .query(Long.class).single();
        db.sql("insert into booking_items (booking_id, vehicle_id, vehicle_name, price, deposit) values (?, ?, 'Ola A', 105000, ?)")
                .params(id, vehicle, online).update();
    }

    @Test
    void onlyOneServerCanSendTheReportOfADay() {
        assertThat(reports.sent(DAY)).isFalse();
        assertThat(reports.lastSent(NINE)).isAtSameInstantAs(NINE.minusDays(1));
        assertThat(reports.claim(DAY, NINE)).isTrue();
        assertThat(reports.claim(DAY, NINE)).isFalse();
        assertThat(reports.sent(DAY)).isTrue();
        assertThat(reports.lastSent(NINE.plusDays(3))).isAtSameInstantAs(NINE);
    }

    @Test
    void aSaleIsInOneReportOnly() {
        long asha = addUser("asha@example.com", null);
        long a = addVehicle("A", 5);
        booking(asha, a, "M1", "CONFIRMED", 5000, NINE);
        booking(asha, a, "M2", "DELIVERED", 105000, NINE.plusHours(1));
        booking(asha, a, "M3", "CANCELLED", 5000, NINE.plusHours(2));
        booking(asha, a, "M4", "PENDING_PAYMENT", 5000, null);
        booking(asha, a, "M5", "CONFIRMED", 5000, NINE.plusDays(1).plusSeconds(1));
        assertThat(reports.sales(NINE, NINE.plusDays(1)))
                .containsExactly(new DailyReportRepository.Sale("Ola A", "M2", "Asha", "9876543210", "asha@example.com", 105000, 0));
    }

    @Test
    void onlyNewEnquiriesArePendingAndTheOldestComesFirst() {
        long a = addVehicle("A", 5);
        change("insert into enquiries (kind, vehicle_id, name, phone, email, message, status, ip) values"
                + " ('QUESTION', " + a + ", 'Meera', '9822222222', 'meera@example.com', 'Hi', 'NEW', 'x'),"
                + " ('QUESTION', null, 'Old', '9800000000', null, 'Hi', 'CONTACTED', 'x'),"
                + " ('INTEREST', null, 'Dev', '9833333333', null, '', 'NEW', 'x')");
        assertThat(reports.pendingEnquiries()).extracting(p -> p.name() + " " + p.phone() + " " + p.email() + " " + p.vehicleName())
                .containsExactly("Meera 9822222222 meera@example.com Ola A", "Dev 9833333333 null null");
    }
}
