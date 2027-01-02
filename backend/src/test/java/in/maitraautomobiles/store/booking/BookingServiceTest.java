package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.cart.CartService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BookingServiceTest {
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final VehicleHolds holds = mock(VehicleHolds.class);
    private final CartService cart = mock(CartService.class);
    private final BookingService service = new BookingService(bookings, holds, cart);

    /** Puts this booking in the pretend database. */
    private Booking stored(Booking b) {
        when(bookings.findByNumber(b.number())).thenReturn(Optional.of(b));
        when(bookings.lock(b.id())).thenReturn(b);
        return b;
    }

    @Test
    void checkingOutFreesOldHoldsBeforeItReadsTheCart() {
        var contact = new ContactDetails("Asha", "9876543210", true, null, null, null, null);
        when(cart.of(7)).thenReturn(List.of(Samples.vehicle(22, 1)));
        when(bookings.insert(7, contact, PayPlan.FULL, List.of(Samples.vehicle(22, 1)))).thenReturn(3L);
        Booking b = stored(Samples.booking().build());
        assertThat(service.startFromCart(7, contact, PayPlan.FULL)).isEqualTo(b);
        var order = inOrder(holds, cart, bookings);
        order.verify(holds).releaseOverdue();
        order.verify(holds).releaseUnpaidOf(7);
        order.verify(cart).of(7);
        order.verify(bookings).insert(eq(7L), any(), any(), any());
        order.verify(holds).hold(3);
    }

    @Test
    void anEmptyCartMakesNoBooking() {
        when(cart.of(7)).thenReturn(List.of());
        assertThatThrownBy(() -> service.startFromCart(7, null, PayPlan.DEPOSIT)).hasMessage("Your cart is empty.");
        verify(bookings, never()).insert(anyLong(), any(), any(), any());
    }

    @Test
    void someoneElsesBookingLooksLikeNone() {
        Booking b = stored(Samples.booking().build());
        assertThat(service.ofCustomer(7, b.number())).isEqualTo(b);
        assertThatThrownBy(() -> service.ofCustomer(8, b.number())).hasMessage("This booking was not found.");
        stored(Samples.booking().request().build());
        assertThatThrownBy(() -> service.ofCustomer(7, b.number())).hasMessage("This booking was not found.");
        assertThatThrownBy(() -> service.get("MA26-1")).hasMessage("This booking was not found.");
    }

    @Test
    void cancellingPutsTheVehicleBackAndOtherStepsDoNot() {
        Booking b = stored(Samples.booking().paid().build());
        service.changeStatus(b.number(), BookingStatus.READY);
        verify(bookings).changeStatus(3, BookingStatus.READY);
        verify(holds, never()).release(any(), any());
        service.changeStatus(b.number(), BookingStatus.CANCELLED);
        verify(holds).release(b, BookingStatus.CANCELLED);
    }

    @Test
    void anUnpaidBookingCannotBeMoved() {
        Booking b = stored(Samples.booking().build());
        assertThatThrownBy(() -> service.changeStatus(b.number(), BookingStatus.DELIVERED)).hasMessageContaining("Only a paid booking");
    }

    @Test
    void theWarningIsRemoved() {
        stored(Samples.booking().build());
        service.clearAttention("MA26-1001");
        verify(bookings).setAttention(3, null);
    }
}
