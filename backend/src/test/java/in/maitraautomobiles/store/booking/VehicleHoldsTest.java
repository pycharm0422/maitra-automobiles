package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.vehicle.VehicleStock;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VehicleHoldsTest {
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final VehicleStock stock = mock(VehicleStock.class);
    private final VehicleHolds holds = new VehicleHolds(bookings, stock);

    @BeforeEach
    void twoVehicles() {
        when(bookings.findItems(3)).thenReturn(List.of(Samples.item(21), Samples.item(22)));
    }

    @Test
    void aHoldTakesEveryVehicle() {
        when(stock.takeOneOfEach(List.of(21L, 22L))).thenReturn(true);
        holds.hold(3);
        verify(bookings).startHold(3);
    }

    @Test
    void aSoldVehicleStopsTheHold() {
        assertThatThrownBy(() -> holds.hold(3)).hasMessageContaining("just been booked by someone else");
        verify(bookings, never()).startHold(anyLong());
    }

    @Test
    void onlyAHeldVehicleGoesBackOnSale() {
        var b = Samples.booking();
        holds.release(b.build(), BookingStatus.CANCELLED);
        verify(stock).giveBackOneOfEach(List.of(21L, 22L));
        verify(bookings).close(3, BookingStatus.CANCELLED);
        b.stockHeld = false;
        holds.release(b.build(), BookingStatus.EXPIRED);
        verify(stock).giveBackOneOfEach(any());
        verify(bookings).close(3, BookingStatus.EXPIRED);
    }

    @Test
    void theJobEndsEveryOverdueBooking() {
        when(bookings.lockOverdue()).thenReturn(List.of(3L));
        when(bookings.lock(3)).thenReturn(Samples.booking().build());
        new HoldExpiryJob(holds).run();
        verify(bookings).close(3, BookingStatus.EXPIRED);
    }

    @Test
    void aNewCheckoutEndsTheCustomersEarlierOne() {
        when(bookings.lockUnpaidOf(7)).thenReturn(List.of(3L));
        when(bookings.lock(3)).thenReturn(Samples.booking().build());
        holds.releaseUnpaidOf(7);
        verify(stock).giveBackOneOfEach(List.of(21L, 22L));
    }
}
