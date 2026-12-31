package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.auth.CustomerAccounts;
import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.vehicle.VehicleCatalog;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PaymentRequestsTest {
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final VehicleHolds holds = mock(VehicleHolds.class);
    private final VehicleCatalog vehicles = mock(VehicleCatalog.class);
    private final CustomerAccounts customers = mock(CustomerAccounts.class);
    private final PaymentRequests requests = new PaymentRequests(bookings, holds, vehicles, customers);

    /** What the admin fills in, for this many rupees. */
    private static RequestInput input(long amount) {
        return new RequestInput("Asha", "9876543210", " ASHA@example.com ", 22L, amount, PayMethod.UPI);
    }

    /** Puts this booking in the pretend database. */
    private Booking stored(Samples.BookingBuilder b) {
        Booking booking = b.build();
        when(bookings.findByNumber("MA26-1001")).thenReturn(Optional.of(booking));
        when(bookings.lock(3)).thenReturn(booking);
        return booking;
    }

    @Test
    void aRequestKeepsTheVehicleForADayAndHasTwoSecretLinks() {
        when(vehicles.get(22)).thenReturn(Samples.vehicle(22, 1));
        when(bookings.insertRequest(any(), any(), any(), any())).thenReturn(3L);
        Booking b = stored(Samples.booking().request());
        assertThat(requests.create(input(105000))).isEqualTo(b);
        var qr = ArgumentCaptor.forClass(String.class);
        var link = ArgumentCaptor.forClass(String.class);
        verify(bookings).insertRequest(eq(input(105000)), qr.capture(), link.capture(), any());
        assertThat(qr.getValue()).matches("[A-Za-z0-9_-]{24}").isNotEqualTo(link.getValue());
        var order = inOrder(holds, bookings);
        order.verify(holds).releaseOverdue();
        order.verify(holds).hold(3);
        order.verify(bookings).holdForADay(3);
    }

    @Test
    void aWrongAmountASoldOutVehicleOrAnAdminsContactIsRefused() {
        when(vehicles.get(22)).thenReturn(Samples.vehicle(22, 1));
        assertThatThrownBy(() -> requests.create(input(105001))).hasMessageContaining("more than the vehicle's price");
        when(vehicles.get(22)).thenReturn(Samples.vehicle(22, 0));
        assertThatThrownBy(() -> requests.create(input(5000))).hasMessageContaining("not available");
        doThrow(ApiException.badRequest("admin")).when(customers).checkNotAdmin("9876543210", "asha@example.com");
        assertThatThrownBy(() -> requests.create(input(5000))).hasMessage("admin");
        verify(bookings, never()).insertRequest(any(), any(), any(), any());
    }

    @Test
    void aBookingThatACustomerMadeIsNotARequest() {
        stored(Samples.booking());
        assertThatThrownBy(() -> requests.get("MA26-1001")).hasMessage("This payment request was not found.");
        assertThatThrownBy(() -> requests.byToken("wrong")).hasMessage("This payment request was not found.");
        assertThatThrownBy(() -> requests.byLoginToken("wrong")).hasMessage("This payment request was not found.");
    }

    @Test
    void anUnpaidRequestIsGivenToWhoeverSignsInButAPaidOneNeverMoves() {
        requests.giveTo(stored(Samples.booking().request()), 12);
        verify(bookings).setUser(3, 12);
        Booking paid = stored(Samples.booking().paid());
        assertThatCode(() -> requests.giveTo(paid, 7)).doesNotThrowAnyException();
        assertThatThrownBy(() -> requests.giveTo(paid, 8)).hasMessageContaining("already paid");
        verify(bookings, never()).setUser(eq(3L), eq(8L));
    }

    @Test
    void onlyAnUnpaidRequestCanBeCancelled() {
        Booking open = stored(Samples.booking().request());
        requests.cancel("MA26-1001");
        verify(holds).release(open, BookingStatus.CANCELLED);
        stored(Samples.booking().request().paid());
        assertThatThrownBy(() -> requests.cancel("MA26-1001")).hasMessageContaining("already paid or closed");
        verify(holds).release(any(), any());
        verify(bookings, never()).setUser(anyLong(), anyLong());
    }

    @Test
    void aCancelledRequestExplainsItself() {
        var b = Samples.booking().request();
        requests.checkNotCancelled(b.build());
        b.status = BookingStatus.CANCELLED;
        assertThatThrownBy(() -> requests.checkNotCancelled(b.build())).hasMessageContaining("was cancelled");
    }
}
