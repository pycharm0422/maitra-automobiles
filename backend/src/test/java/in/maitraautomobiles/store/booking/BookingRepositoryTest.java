package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import in.maitraautomobiles.store.common.IndiaTime;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BookingRepositoryTest extends DatabaseTest {
    @Autowired BookingRepository bookings;
    @Autowired VehicleCatalog vehicles;
    private long user;
    private long scooter;

    @BeforeEach
    void aCustomerAndAScooter() {
        user = addUser("asha@example.com", "+919876543210");
        scooter = addVehicle("S1 X", 2);
    }

    /** Stores a booking for delivery. */
    private long book() {
        return bookings.insert(user, new ContactDetails(" Asha ", "+91 98765 43210", false, "1 MG Road", "Pune", "Maharashtra", "411001"),
                PayPlan.DEPOSIT, List.of(vehicles.get(scooter)));
    }

    /** Stores a request that an admin made. */
    private long request(String token) {
        return bookings.insertRequest(new RequestInput("Asha", "9876543210", null, scooter, 20000L, PayMethod.CARD), token, "link-" + token, vehicles.get(scooter));
    }

    @Test
    void aBookingKeepsThePricesOfItsDay() {
        long id = book();
        change("update vehicles set price = 200000");
        Booking b = bookings.lock(id);
        assertThat(b.number()).matches("MA%d-\\d+".formatted(ZonedDateTime.now(IndiaTime.ZONE).getYear() % 100));
        assertThat(b.customerName()).isEqualTo("Asha");
        assertThat(b.phone()).isEqualTo("9876543210");
        assertThat(b.email()).isEqualTo("asha@example.com");
        assertThat(b.status()).isEqualTo(BookingStatus.PENDING_PAYMENT);
        assertThat(b.priceTotal()).isEqualTo(105000);
        assertThat(bookings.findItems(id)).containsExactly(new BookingItem(scooter, "Ola S1 X", 105000, 5000));
        assertThat(bookings.findByNumber(b.number())).contains(b);
        assertThat(bookings.findByUser(user)).containsExactly(b).isEqualTo(bookings.findAll());
    }

    @Test
    void aFullPaymentLeavesNoBalance() {
        long id = bookings.insert(user, new ContactDetails("Asha", "9876543210", true, null, null, null, null), PayPlan.FULL,
                List.of(vehicles.get(scooter), vehicles.get(addVehicle("S1 Pro", 1))));
        Booking b = bookings.lock(id);
        assertThat(b.depositTotal()).isEqualTo(210000);
        assertThat(b.balance()).isZero();
        assertThat(bookings.findItems(id)).allSatisfy(i -> assertThat(i.deposit()).isEqualTo(105000));
    }

    @Test
    void aRequestHasNoAccountUntilItGetsOne() {
        long own = book();
        long id = request("t1");
        Booking b = bookings.findByPayToken("t1").orElseThrow();
        assertThat(b.id()).isEqualTo(id);
        assertThat(b.userId()).isNull();
        assertThat(b.depositTotal()).isEqualTo(20000);
        assertThat(b.payMethod()).isEqualTo(PayMethod.CARD);
        assertThat(bookings.findByLoginToken("link-t1")).contains(b);
        assertThat(bookings.findByLoginToken("t1")).isEmpty();
        assertThat(bookings.findRequests()).containsExactly(b);
        bookings.setUser(id, user);
        assertThat(bookings.findByUser(user)).extracting(Booking::id).containsExactly(id, own);
        // Checking out a cart must not end what an admin made.
        assertThat(bookings.lockUnpaidOf(user)).containsExactly(own);
    }

    @Test
    void aHoldRunsOutAfterThirtyMinutesOrADay() {
        long id = book();
        bookings.startHold(id);
        assertThat(number("select extract(epoch from hold_expires_at - now())::bigint from bookings")).isEqualTo(1800);
        assertThat(bookings.lockOverdue()).isEmpty();
        bookings.holdForADay(id);
        bookings.startHold(id);
        assertThat(number("select extract(epoch from hold_expires_at - now())::bigint from bookings")).isEqualTo(86400);
        change("update bookings set hold_expires_at = now() - interval '1 second'");
        assertThat(bookings.lockOverdue()).containsExactly(id);
        bookings.close(id, BookingStatus.EXPIRED);
        assertThat(bookings.lockOverdue()).isEmpty();
        assertThat(bookings.lock(id).stockHeld()).isFalse();
    }

    @Test
    void anOrderIsReplacedOnlyByARequestThatKnewIt() {
        long id = book();
        assertThat(bookings.setProviderOrder(id, null, "demo_1")).isEqualTo("demo_1");
        assertThat(bookings.setProviderOrder(id, "demo_1", "order_1")).isEqualTo("order_1");
        assertThat(bookings.setProviderOrder(id, null, "order_2")).as("too late").isEqualTo("order_1");
    }

    @Test
    void aPaidBookingNoLongerRunsOut() {
        long id = book();
        bookings.startHold(id);
        bookings.setProviderOrder(id, null, "order_1");
        assertThat(bookings.findByProviderOrder("order_1")).get().extracting(Booking::id).isEqualTo(id);
        bookings.confirm(id, true, "Look at this");
        Booking b = bookings.lock(id);
        assertThat(b.paid()).isTrue();
        assertThat(b.holdExpiresAt()).isNull();
        assertThat(b.attention()).isEqualTo("Look at this");
        bookings.setAttention(id, null);
        bookings.changeStatus(id, BookingStatus.DELIVERED);
        assertThat(bookings.lock(id)).satisfies(x -> {
            assertThat(x.attention()).isNull();
            assertThat(x.status()).isEqualTo(BookingStatus.DELIVERED);
        });
    }
}
