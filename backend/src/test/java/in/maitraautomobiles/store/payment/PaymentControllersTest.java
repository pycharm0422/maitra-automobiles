package in.maitraautomobiles.store.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.booking.Booking;
import in.maitraautomobiles.store.booking.BookingPayments;
import in.maitraautomobiles.store.booking.BookingService;
import in.maitraautomobiles.store.booking.PaymentRequests;
import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.Hashing;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.json.JsonMapper;

/** PaymentController, DemoPaymentController, RazorpayController and RazorpayWebhookController with stand-in helpers. */
class PaymentControllersTest {
    private final PaymentService payments = mock(PaymentService.class);
    private final PaymentRepository history = mock(PaymentRepository.class);
    private final BookingService bookings = mock(BookingService.class);
    private final PaymentRequests requests = mock(PaymentRequests.class);
    private final BookingPayments bookingPayments = mock(BookingPayments.class);
    private final RazorpaySignatures signatures = new RazorpaySignatures(Samples.settings());
    private final RazorpayController razorpay = new RazorpayController(payments, bookings, requests, signatures);
    private final RazorpayWebhookController webhook = new RazorpayWebhookController(payments, bookingPayments, signatures, JsonMapper.builder().build());

    /** Makes this the booking of customer 7, of the QR code and of the order. */
    private Booking stored(Samples.BookingBuilder b) {
        b.orderId = "order_1";
        Booking booking = b.build();
        when(bookings.ofCustomer(7, "MA26-1001")).thenReturn(booking);
        when(bookings.itemsOf(booking)).thenReturn(List.of(Samples.item(22)));
        when(requests.byToken("qr-token")).thenReturn(booking);
        when(bookingPayments.byProviderOrder("order_1")).thenReturn(Optional.of(booking));
        return booking;
    }

    /** Sends a message as Razorpay does, with the right signature. */
    private void razorpaySends(String event, String payment) {
        String body = "{\"event\":\"" + event + "\",\"payload\":{\"payment\":{\"entity\":" + payment + "}}}";
        webhook.receive(body.getBytes(StandardCharsets.UTF_8), Hashing.hmacSha256("hook-secret", body));
    }

    @Test
    void aPaymentStartsForACustomerOrAQrCode() {
        var controller = new PaymentController(payments, history, bookings, requests);
        Booking b = stored(Samples.booking().request());
        controller.start("MA26-1001", Samples.customer(7));
        controller.startRequest("qr-token");
        verify(payments, org.mockito.Mockito.times(2)).start(b);
        assertThat(controller.request("qr-token").toString()).contains("MA26-1001", "Asha").doesNotContain("9876543210", "asha@example.com");
        controller.all();
        verify(history).findAll();
    }

    @Test
    void thePretendScreenPaysOrFails() {
        var demo = new DemoPaymentController(payments, bookings, requests);
        Booking b = stored(Samples.booking());
        demo.choose("MA26-1001", new DemoPaymentController.Choice(true), Samples.customer(7));
        verify(payments).succeeded(eq(b), startsWith("demo_pay_"), eq("demo"));
        demo.chooseForRequest("qr-token", new DemoPaymentController.Choice(false));
        verify(payments).failed(eq(b), any(), eq("demo"), any());
        when(requests.byToken("new")).thenReturn(Samples.booking().request().build());
        assertThatThrownBy(() -> demo.chooseForRequest("new", new DemoPaymentController.Choice(true))).hasMessage("Start the payment first.");
    }

    @Test
    void theBrowsersReportCountsOnlyWithTheRightSignature() {
        Booking b = stored(Samples.booking());
        String right = Hashing.hmacSha256("key-secret", "order_1|pay_1");
        razorpay.succeeded("MA26-1001", new RazorpayController.Success("pay_1", right), Samples.customer(7));
        razorpay.requestSucceeded("qr-token", new RazorpayController.Success("pay_1", right));
        verify(payments, org.mockito.Mockito.times(2)).succeeded(b, "pay_1", null);
        assertThatThrownBy(() -> razorpay.requestSucceeded("qr-token", new RazorpayController.Success("pay_2", right))).hasMessageContaining("could not verify");
        verify(payments, never()).succeeded(b, "pay_2", null);
    }

    @Test
    void aFailureIsRecordedOnlyWhileTheBookingIsUnpaid() {
        Booking b = stored(Samples.booking());
        razorpay.failed("MA26-1001", new RazorpayController.Failure("pay_1", "No money"), Samples.customer(7));
        verify(payments).failed(b, "pay_1", null, "No money");
        Booking paid = stored(Samples.booking().paid());
        razorpay.requestFailed("qr-token", new RazorpayController.Failure("pay_1", "No money"));
        verify(payments, never()).failed(eq(paid), any(), any(), any());
    }

    @Test
    void aMessageFromSomeoneElseIsRefused() {
        assertThatThrownBy(() -> webhook.receive("{}".getBytes(), "wrong"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void razorpaysOwnMessageConfirmsOrRecords() {
        Booking b = stored(Samples.booking());
        razorpaySends("payment.captured", "{\"id\":\"pay_1\",\"order_id\":\"order_1\",\"amount\":500000,\"method\":\"upi\"}");
        verify(payments).succeeded(b, "pay_1", "upi");
        razorpaySends("payment.failed", "{\"id\":\"pay_2\",\"order_id\":\"order_1\",\"amount\":500000,\"error_description\":\"Declined\"}");
        verify(payments).failed(b, "pay_2", null, "Declined");
    }

    @Test
    void aWrongAmountAnUnknownOrderOrAnotherEventChangesNothing() {
        stored(Samples.booking());
        razorpaySends("payment.captured", "{\"id\":\"pay_1\",\"order_id\":\"order_1\",\"amount\":100}");
        razorpaySends("payment.captured", "{\"id\":\"pay_1\",\"order_id\":\"order_2\",\"amount\":500000}");
        razorpaySends("payment.authorized", "{\"id\":\"pay_1\",\"order_id\":\"order_1\",\"amount\":500000}");
        razorpaySends("refund.created", "{}");
        verifyNoInteractions(payments);
    }
}
