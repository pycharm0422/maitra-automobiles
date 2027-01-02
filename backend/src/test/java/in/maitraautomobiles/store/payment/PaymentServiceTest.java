package in.maitraautomobiles.store.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingPayments;
import in.maitraautomobiles.store.booking.PayMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {
    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final PaymentRepository history = mock(PaymentRepository.class);
    private final BookingPayments bookings = mock(BookingPayments.class);
    private final PaymentService payments = new PaymentService(gateway, history, bookings);

    @BeforeEach
    void razorpay() {
        when(gateway.mode()).thenReturn("razorpay");
        when(gateway.publicKey()).thenReturn("rzp_test_x");
        when(gateway.createOrder("MA26-1001", 5000)).thenReturn("order_1");
        when(bookings.prepare(any())).thenAnswer(x -> x.getArgument(0));
        when(bookings.saveProviderOrder(any(), any())).thenAnswer(x -> x.getArgument(1));
    }

    @Test
    void theFirstTryMakesAnOrderInPaise() {
        Booking b = Samples.booking().build();
        assertThat(payments.start(b)).isEqualTo(new PaymentService.Checkout("razorpay", "rzp_test_x", "order_1", 500000, "MA26-1001", "Asha",
                "9876543210", "asha@example.com", PayMethod.ANY));
        verify(bookings).saveProviderOrder(b, "order_1");
    }

    @Test
    void theCustomerGetsTheStoredOrderWhenAnotherRequestWasFaster() {
        when(bookings.saveProviderOrder(any(), any())).thenReturn("order_first");
        assertThat(payments.start(Samples.booking().build()).orderId()).isEqualTo("order_first");
    }

    @Test
    void aRetryUsesTheSameOrderUnlessAnotherCompanyMadeIt() {
        var b = Samples.booking().request();
        b.orderId = "order_0";
        when(gateway.made("order_0")).thenReturn(true);
        assertThat(payments.start(b.build())).satisfies(c -> {
            assertThat(c.orderId()).isEqualTo("order_0");
            assertThat(c.payMethod()).isEqualTo(PayMethod.UPI);
        });
        verify(gateway, never()).createOrder(any(), anyLong());
        b.orderId = "demo_1";
        assertThat(payments.start(b.build()).orderId()).isEqualTo("order_1");
    }

    @Test
    void onlyTheFirstReportOfAPaymentConfirms() {
        Booking b = Samples.booking().build();
        when(history.addSuccess(3, "pay_1", 5000, "upi")).thenReturn(true, false);
        payments.succeeded(b, "pay_1", "upi");
        payments.succeeded(b, "pay_1", "upi");
        verify(bookings).confirm(3, "pay_1");
    }

    @Test
    void onlyTheFirstFailedTryIsAnnounced() {
        when(history.addFailure(3, "pay_1", 5000, null, "No money")).thenReturn(true);
        payments.failed(Samples.booking().build(), "pay_1", null, "No money");
        payments.failed(Samples.booking().build(), "pay_2", null, "Declined");
        verify(history).addFailure(3, "pay_2", 5000, null, "Declined");
        verify(bookings).failed(3, "No money");
        verify(bookings, never()).failed(3, "Declined");
        verify(bookings, never()).confirm(anyLong(), any());
    }
}
