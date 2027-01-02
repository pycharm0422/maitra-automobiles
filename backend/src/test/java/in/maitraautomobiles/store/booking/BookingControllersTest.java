package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.auth.LinkLogin;
import in.maitraautomobiles.store.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** BookingController, AdminBookingController, AdminRequestController and PayLinkController with stand-in helpers. */
class BookingControllersTest {
    private final BookingService bookings = mock(BookingService.class);
    private final PaymentRequests requests = mock(PaymentRequests.class);
    private final RequestDelivery delivery = mock(RequestDelivery.class);
    private final LinkLogin login = mock(LinkLogin.class);
    private final AdminRequestController admin = new AdminRequestController(requests, bookings, delivery, Samples.settings());
    private final PayLinkController link = new PayLinkController(requests, login);

    @BeforeEach
    void oneVehicle() {
        when(bookings.itemsOf(any())).thenReturn(List.of(Samples.item(22)));
    }

    @Test
    void aCustomerSeesTheirBookingWithoutTheAdminsNotes() {
        var controller = new BookingController(bookings);
        var b = Samples.booking();
        b.attention = "Paid twice.";
        when(bookings.ofCustomer(7, "MA26-1001")).thenReturn(b.build());
        when(bookings.ofCustomer(7)).thenReturn(List.of(b.build()));
        when(bookings.startFromCart(7, null, PayPlan.FULL)).thenReturn(b.build());
        assertThat(controller.one("MA26-1001", Samples.customer(7)).toString()).contains("MA26-1001", "Ola S1 X").doesNotContain("Paid twice");
        assertThat(controller.mine(Samples.customer(7))).containsExactly(controller.start(null, PayPlan.FULL, Samples.customer(7)));
    }

    @Test
    void theAdminSeesChangesAndExportsBookings() {
        var controller = new AdminBookingController(bookings, new BookingCsv(bookings));
        Booking b = Samples.booking().paid().build();
        when(bookings.all()).thenReturn(List.of(b));
        when(bookings.get("MA26-1001")).thenReturn(b);
        when(bookings.changeStatus("MA26-1001", BookingStatus.READY)).thenReturn(b);
        assertThat(controller.all()).singleElement().satisfies(v -> assertThat(v.items()).hasSize(1));
        assertThat(controller.changeStatus("MA26-1001", new AdminBookingController.NewStatus(BookingStatus.READY)).number()).isEqualTo("MA26-1001");
        controller.clearAttention("MA26-1001");
        verify(bookings).clearAttention("MA26-1001");
        assertThat(new String(controller.export().getBody(), StandardCharsets.UTF_8)).contains("MA26-1001");
        assertThat(controller.export().getHeaders().getFirst("Content-Disposition")).contains("bookings.csv");
    }

    @Test
    void aLinkUsesTheAddressThatTheAdminSees() {
        Booking b = Samples.booking().request().build();
        when(requests.get("MA26-1001")).thenReturn(b);
        var email = new AdminRequestController.SendInput(Channel.EMAIL);
        admin.send("MA26-1001", email, "https://test.app.github.dev");
        verify(delivery).send(b, Channel.EMAIL, "https://test.app.github.dev");
        admin.send("MA26-1001", email, null);
        admin.send("MA26-1001", email, "null");
        verify(delivery, org.mockito.Mockito.times(2)).send(b, Channel.EMAIL, "https://store.example");
    }

    @Test
    void theAdminMakesReadsAndCancelsRequests() {
        Booking b = Samples.booking().request().build();
        when(requests.all()).thenReturn(List.of(b));
        when(requests.get("MA26-1001")).thenReturn(b);
        when(requests.create(null)).thenReturn(b);
        when(requests.cancel("MA26-1001")).thenReturn(b);
        var view = admin.one("MA26-1001");
        assertThat(view.vehicle()).isEqualTo("Ola S1 X");
        assertThat(view.balance()).isEqualTo(100000);
        assertThat(List.of(admin.create(null), admin.cancel("MA26-1001"), admin.all().getFirst())).containsOnly(view);
    }

    @Test
    void aLinkSignsInGivesTheBookingAndThenOpensTheSession() {
        Booking b = Samples.booking().request().build();
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        when(requests.byLoginToken("link-token")).thenReturn(b);
        when(login.signIn("9876543210", "123456", "Asha", "9876543210", "asha@example.com")).thenReturn(Samples.customer(12));
        assertThat(link.login("link-token", new PayLinkController.LinkInput("123456", Channel.WHATSAPP), request, response))
                .isEqualTo(new PayLinkController.LinkView("MA26-1001", "Asha")).isEqualTo(link.view("link-token"));
        var order = inOrder(requests, login);
        order.verify(login).signIn(anyString(), any(), any(), any(), any());
        order.verify(requests).giveTo(b, 12);
        order.verify(login).open(Samples.customer(12), request, response);
    }

    @Test
    void theLinkOfACancelledRequestDoesNotUseUpTheCode() {
        when(requests.byLoginToken("link-token")).thenReturn(Samples.booking().request().build());
        doThrow(ApiException.conflict("cancelled")).when(requests).checkNotCancelled(any());
        assertThatThrownBy(() -> link.login("link-token", new PayLinkController.LinkInput("123456", Channel.EMAIL), null, null)).hasMessage("cancelled");
        verifyNoInteractions(login);
    }
}
