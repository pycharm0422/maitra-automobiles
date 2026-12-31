package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.auth.CustomerAccounts;
import in.maitraautomobiles.store.auth.LinkLogin;
import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.mail.EmailSender;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

/** RequestDelivery with its real message and senders. Only the mail account and the login are stand-ins. */
class RequestDeliveryTest {
    private final BookingService bookings = mock(BookingService.class);
    private final LinkLogin login = mock(LinkLogin.class);
    private final CustomerAccounts customers = mock(CustomerAccounts.class);
    private final EmailSender email = mock(EmailSender.class);
    private final RequestDelivery delivery = new RequestDelivery(bookings, login, customers,
            List.of(new EmailRequestSender(email), new WhatsAppRequestSender()));

    @BeforeEach
    void oneVehicleAndCode() {
        when(bookings.itemsOf(any())).thenReturn(List.of(Samples.item(22)));
        when(login.newCode(any())).thenReturn("123456");
    }

    @Test
    void theEmailHasTheLinkTheCodeAndTheAmount() {
        assertThat(delivery.send(Samples.booking().request().build(), Channel.EMAIL, "https://store.example")).isNull();
        verify(login).newCode("asha@example.com");
        var text = ArgumentCaptor.forClass(String.class);
        verify(email).send(eq("asha@example.com"), eq("Pay ₹5,000 to book your Ola S1 X"), text.capture());
        assertThat(text.getValue()).contains("Hello Asha", "https://store.example/pay-link/link-token?otp=123456&via=email",
                "Your OTP is 123456", "10 minutes").doesNotContain("qr-token");
    }

    @Test
    void whatsAppOpensTheCustomersChatWithTheWholeText() {
        String address = delivery.send(Samples.booking().request().build(), Channel.WHATSAPP, "https://store.example");
        verify(login).newCode("9876543210");
        assertThat(address).startsWith("https://wa.me/919876543210?text=").doesNotContain("+", " ");
        assertThat(URI.create(address)).isNotNull();
        assertThat(URLDecoder.decode(address.split("text=")[1], StandardCharsets.UTF_8))
                .contains("₹5,000", "https://store.example/pay-link/link-token?otp=123456&via=whatsapp\n");
    }

    @Test
    void nothingIsSentForAPaidRequestOrToAMissingEmail() {
        assertThatThrownBy(() -> delivery.send(Samples.booking().request().paid().build(), Channel.EMAIL, "x")).hasMessageContaining("already paid");
        var b = Samples.booking().request();
        b.email = null;
        assertThatThrownBy(() -> delivery.send(b.build(), Channel.EMAIL, "x")).hasMessage("This request has no email.");
        doThrow(ApiException.badRequest("admin")).when(customers).checkNotAdmin(any(), any());
        assertThatThrownBy(() -> delivery.send(Samples.booking().request().build(), Channel.EMAIL, "x")).hasMessage("admin");
        verifyNoInteractions(login, email);
    }

    @Test
    void anEmailThatFailsTellsTheAdminWhatToDo() {
        doThrow(new IllegalStateException("down")).when(email).send(any(), any(), any());
        assertThatThrownBy(() -> delivery.send(Samples.booking().request().build(), Channel.EMAIL, "x"))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status()).isEqualTo(HttpStatus.BAD_GATEWAY))
                .hasMessageContaining("use WhatsApp");
    }
}
