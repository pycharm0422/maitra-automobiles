package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.auth.CustomerAccounts;
import in.maitraautomobiles.store.cart.CartService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

class BookingPaymentsTest {
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final VehicleHolds holds = mock(VehicleHolds.class);
    private final CartService cart = mock(CartService.class);
    private final CustomerAccounts customers = mock(CustomerAccounts.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final BookingPayments payments = new BookingPayments(bookings, holds, cart, customers, events);

    @BeforeEach
    void oneVehicle() {
        when(bookings.findItems(3)).thenReturn(List.of(Samples.item(22)));
    }

    /** Puts this booking in the pretend database. */
    private Booking stored(Samples.BookingBuilder b) {
        Booking booking = b.build();
        when(bookings.lock(3)).thenReturn(booking);
        return booking;
    }

    @Test
    void aPaymentAttemptKeepsOrRenewsTheHold() {
        var b = Samples.booking();
        payments.prepare(stored(b));
        verify(bookings).startHold(3);
        verify(holds, never()).hold(anyLong());
        b.stockHeld = false;
        b.status = BookingStatus.EXPIRED;
        payments.prepare(stored(b));
        verify(holds).hold(3);
    }

    @Test
    void aPaidOrCancelledBookingCannotBePaidAgain() {
        Booking paid = stored(Samples.booking().paid());
        assertThatThrownBy(() -> payments.prepare(paid)).hasMessageContaining("already paid or closed");
        var cancelled = Samples.booking();
        cancelled.status = BookingStatus.CANCELLED;
        Booking closed = stored(cancelled);
        assertThatThrownBy(() -> payments.prepare(closed)).hasMessageContaining("already paid or closed");
    }

    @Test
    void aPaymentConfirmsEmptiesTheCartAndTellsEveryone() {
        stored(Samples.booking());
        payments.confirm(3, "pay_1");
        verify(bookings).confirm(3, true, null);
        verify(cart).remove(7, List.of(22L));
        verify(events).publishEvent(any(BookingConfirmed.class));
        verifyNoInteractions(customers);
    }

    @Test
    void someoneWhoPaysThroughTheQrCodeIsRegistered() {
        stored(Samples.booking().request());
        when(customers.register("Asha", "9876543210", "asha@example.com")).thenReturn(12L);
        payments.confirm(3, "pay_1");
        verify(bookings).setUser(3, 12);
    }

    @Test
    void aSecondPaymentIsFlaggedForARefund() {
        stored(Samples.booking().paid());
        payments.confirm(3, "pay_2");
        verify(bookings).setAttention(eq(3L), contains("Refund payment pay_2"));
        verify(bookings, never()).confirm(anyLong(), anyBoolean(), any());
        verifyNoInteractions(events);
    }

    @Test
    void aLatePaymentTakesTheVehicleAgainOrIsFlagged() {
        var late = Samples.booking();
        late.stockHeld = false;
        late.status = BookingStatus.EXPIRED;
        stored(late);
        when(holds.tryTake(3)).thenReturn(true, false);
        payments.confirm(3, "pay_1");
        verify(bookings).confirm(3, true, null);
        payments.confirm(3, "pay_1");
        verify(bookings).confirm(eq(3L), eq(false), contains("no longer in stock"));
    }

    @Test
    void aPaymentForACancelledRequestIsFlaggedForTheAdmin() {
        var cancelled = Samples.booking().request();
        cancelled.stockHeld = false;
        cancelled.status = BookingStatus.CANCELLED;
        stored(cancelled);
        when(holds.tryTake(3)).thenReturn(true);
        payments.confirm(3, "pay_1");
        verify(bookings).confirm(eq(3L), eq(true), contains("cancelled"));
    }

    @Test
    void aFailedPaymentIsAnnouncedUnlessTheCustomerHasPaidMeanwhile() {
        Booking unpaid = stored(Samples.booking());
        payments.failed(3, "Declined");
        verify(events).publishEvent(new PaymentFailed(unpaid, List.of(Samples.item(22)), "Declined"));
        stored(Samples.booking().paid());
        payments.failed(3, "Late report");
        verifyNoMoreInteractions(events);
    }
}
