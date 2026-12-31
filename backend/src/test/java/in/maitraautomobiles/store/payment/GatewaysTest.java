package in.maitraautomobiles.store.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.common.Hashing;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestClient;

/** RazorpayGateway, DemoGateway and RazorpaySignatures. Nothing leaves this computer, because the replies are made here. */
class GatewaysTest {
    private final List<String> calls = new ArrayList<>();

    /** Makes the Razorpay gateway, which gets this reply to every call. No status means that the network is down. */
    private RazorpayGateway razorpay(String keySecret, HttpStatus status, String reply) {
        var s = new Samples.Settings();
        s.keySecret = keySecret;
        return new RazorpayGateway(s.build(), RestClient.builder().requestInterceptor((request, body, next) -> {
            calls.add(request.getURI() + " " + new String(body, StandardCharsets.UTF_8));
            if (status == null) {
                throw new IOException("no network");
            }
            var response = new MockClientHttpResponse(reply.getBytes(StandardCharsets.UTF_8), status);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            return response;
        }));
    }

    @Test
    void razorpayGetsTheAmountInPaise() {
        RazorpayGateway gateway = razorpay("s", HttpStatus.OK, "{\"id\":\"order_9\"}");
        assertThat(gateway.createOrder("MA26-1001", 5000)).isEqualTo("order_9");
        assertThat(calls).singleElement().asString().startsWith("https://pay.example/v1/orders ")
                .contains("\"amount\":500000", "\"currency\":\"INR\"", "\"receipt\":\"MA26-1001\"");
        assertThat(gateway.mode()).isEqualTo("razorpay");
        assertThat(gateway.publicKey()).isEqualTo("rzp_test_x");
        assertThat(gateway.made("order_9")).isTrue();
        assertThat(gateway.made("demo_9")).isFalse();
    }

    @Test
    void eachKindOfTroubleHasItsOwnMessage() {
        assertThatThrownBy(() -> razorpay("", HttpStatus.OK, "{}").createOrder("x", 1)).hasMessageContaining("not set up yet");
        assertThat(calls).isEmpty();
        assertThatThrownBy(() -> razorpay("s", HttpStatus.UNAUTHORIZED, "{}").createOrder("x", 1)).hasMessageContaining("keys");
        assertThatThrownBy(() -> razorpay("s", HttpStatus.INTERNAL_SERVER_ERROR, "{}").createOrder("x", 1)).hasMessageContaining("not responding");
        assertThatThrownBy(() -> razorpay("s", null, "").createOrder("x", 1)).hasMessageContaining("not responding");
    }

    @Test
    void thePretendGatewayRecognisesOnlyItsOwnOrders() {
        var demo = new DemoGateway();
        String order = demo.createOrder("x", 1);
        assertThat(demo.made(order)).isTrue();
        assertThat(demo.made("order_9")).isFalse();
        assertThat(order).isNotEqualTo(demo.createOrder("x", 1));
        assertThat(demo.mode() + demo.publicKey()).isEqualTo("demo");
    }

    @Test
    void onlyRazorpaysOwnSignaturesAreValid() {
        var signatures = new RazorpaySignatures(Samples.settings());
        String right = Hashing.hmacSha256("key-secret", "order_1|pay_1");
        assertThat(signatures.validPayment("order_1", "pay_1", right)).isTrue();
        assertThat(signatures.validPayment("order_1", "pay_2", right)).isFalse();
        assertThat(signatures.validPayment(null, "pay_1", right)).isFalse();
        assertThat(signatures.validWebhook("{}".getBytes(), Hashing.hmacSha256("hook-secret", "{}"))).isTrue();
        assertThat(signatures.validWebhook("{ }".getBytes(), Hashing.hmacSha256("hook-secret", "{}"))).isFalse();
        assertThat(signatures.validWebhook("{}".getBytes(), null)).isFalse();
        var none = new Samples.Settings();
        none.keySecret = "";
        none.webhookSecret = "";
        assertThat(new RazorpaySignatures(none.build()).validPayment("order_1", "pay_1", right)).isFalse();
        assertThat(new RazorpaySignatures(none.build()).validWebhook("{}".getBytes(), "x")).isFalse();
    }
}
