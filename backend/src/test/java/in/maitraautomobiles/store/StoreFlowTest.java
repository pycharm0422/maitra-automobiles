package in.maitraautomobiles.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import in.maitraautomobiles.store.booking.HoldExpiryJob;
import in.maitraautomobiles.store.common.Hashing;
import in.maitraautomobiles.store.mail.EmailSender;
import in.maitraautomobiles.store.sms.SmsSender;
import com.sun.net.httpserver.HttpServer;
import java.net.CookieManager;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Runs the real server and a real PostgreSQL, with a stand-in for Razorpay and email. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${TEST_DB_NAME:maitra_test}",
        "app.secret=test-secret-test-secret-test-secret-1234", "app.admin-emails=Boss@Example.com",
        "app.payments.mode=razorpay", "app.payments.key-id=rzp_test_x", "app.payments.key-secret=key-secret",
        "app.payments.webhook-secret=hook-secret", "app.seed-samples=false",
        // No queue and no timetable, so the tests see each email at once and get only those that they cause.
        "app.rabbitmq-url=", "app.daily-report-cron=-"})
@ActiveProfiles("test")
class StoreFlowTest {
    static final AtomicInteger ORDERS = new AtomicInteger();
    static volatile boolean razorpayDown;
    static volatile boolean keysRefused;
    static volatile String lastOrderRequest;
    /** When set, Razorpay answers only once this many requests for an order have arrived. */
    static volatile CountDownLatch waitForAll;
    static final HttpServer RAZORPAY = startRazorpay();

    @DynamicPropertySource
    static void razorpay(DynamicPropertyRegistry r) {
        r.add("app.payments.api-url", () -> "http://localhost:" + RAZORPAY.getAddress().getPort());
    }

    static HttpServer startRazorpay() {
        try {
            HttpServer s = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            s.createContext("/v1/orders", x -> {
                lastOrderRequest = x.getRequestHeaders().getFirst("Authorization") + " "
                        + new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                waitForTheOthers();
                byte[] out = ("{\"id\":\"order_" + ORDERS.incrementAndGet() + "\"}").getBytes();
                x.getResponseHeaders().add("Content-Type", "application/json");
                x.sendResponseHeaders(keysRefused ? 401 : razorpayDown ? 500 : 200, out.length);
                x.getResponseBody().write(out);
                x.close();
            });
            s.setExecutor(Executors.newCachedThreadPool(Thread.ofPlatform().daemon().factory()));
            s.start();
            return s;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Holds a reply back until waitForAll is complete, for 5 seconds at most. */
    static void waitForTheOthers() {
        CountDownLatch all = waitForAll;
        if (all != null) {
            all.countDown();
            try {
                all.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @LocalServerPort int port;
    @Autowired JdbcClient db;
    @Autowired JsonMapper json;
    @Autowired HoldExpiryJob holdExpiry;
    @MockitoBean EmailSender mail;
    @MockitoBean SmsSender sms;

    @BeforeEach
    void clean() {
        db.sql("truncate users, login_codes, password_attempts, vehicles, bookings, payments, enquiries, store_settings, daily_reports restart identity cascade").update();
        razorpayDown = false;
        waitForAll = null;
        org.mockito.Mockito.when(mail.ready()).thenReturn(true);
        keysRefused = false;
    }

    // ---- A small browser: keeps cookies and sends the CSRF token, like the React app does.

    record Reply(int status, JsonNode body, String text, HttpResponse<byte[]> raw) {}

    class Browser {
        final CookieManager cookies = new CookieManager();
        final HttpClient http = HttpClient.newBuilder().cookieHandler(cookies).build();

        Browser() {
            get("/api/config");
        }

        Reply get(String path) {
            return sendWith(HttpRequest.newBuilder(uri(path)).GET(), http);
        }

        Reply post(String path, String body) {
            return call("POST", path, body);
        }

        Reply call(String method, String path, String body) {
            var r = HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
            cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("XSRF-TOKEN"))
                    .findFirst().ifPresent(c -> r.header("X-XSRF-TOKEN", c.getValue()));
            return sendWith(r, http);
        }

        Browser login(String email) {
            assertThat(post("/api/auth/code", "{\"contact\":\"" + email + "\"}").status()).isEqualTo(200);
            assertThat(post("/api/auth/verify", "{\"contact\":\"" + email + "\",\"code\":\"" + sentCode(email) + "\"}").status())
                    .isEqualTo(200);
            get("/api/me");
            return this;
        }

        /** Chooses a password on the password page, with a code sent to this email. */
        Reply setPassword(String email, String password) {
            db.sql("delete from login_codes").update();
            assertThat(post("/api/auth/code", "{\"contact\":\"" + email + "\"}").status()).isEqualTo(200);
            return post("/api/auth/verify", "{\"contact\":\"" + email + "\",\"code\":\"" + sentCode(email)
                    + "\",\"password\":\"" + password + "\"}");
        }

        /** Puts vehicles in the cart and starts a booking. */
        JsonNode book(long... vehicleIds) {
            for (long id : vehicleIds) {
                assertThat(call("PUT", "/api/cart/" + id, "").status()).isEqualTo(200);
            }
            Reply r = post("/api/bookings", CONTACT);
            assertThat(r.status()).as(r.text()).isEqualTo(200);
            return r.body();
        }

        String startPayment(String number) {
            Reply r = post("/api/bookings/" + number + "/pay", "");
            assertThat(r.status()).as(r.text()).isEqualTo(200);
            return r.body().path("orderId").asString();
        }

        Reply finishPayment(String number, String orderId, String paymentId) {
            String signature = Hashing.hmacSha256("key-secret", orderId + "|" + paymentId);
            return post("/api/bookings/" + number + "/payment",
                    "{\"paymentId\":\"" + paymentId + "\",\"signature\":\"" + signature + "\"}");
        }

        String status(String number) {
            return get("/api/bookings/" + number).body().path("status").asString();
        }
    }

    static final String CONTACT = """
            {"name":"Asha","phone":"9876543210","address":"12 MG Road","city":"Pune","state":"Maharashtra","pincode":"411001"}""";

    URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    Reply send(HttpRequest.Builder r, HttpClient http) throws Exception {
        var res = http.send(r.build(), HttpResponse.BodyHandlers.ofByteArray());
        String text = new String(res.body(), StandardCharsets.UTF_8);
        boolean isJson = res.headers().firstValue("Content-Type").orElse("").contains("json");
        return new Reply(res.statusCode(), isJson ? json.readTree(text) : null, text, res);
    }

    Reply sendWith(HttpRequest.Builder r, HttpClient http) {
        try {
            return send(r, http);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    String sentCode(String email) {
        var subject = ArgumentCaptor.forClass(String.class);
        verify(mail, org.mockito.Mockito.atLeastOnce()).send(eq(email.toLowerCase()), subject.capture(), contains("login code"));
        return subject.getAllValues().getLast().substring(0, 6);
    }

    String textedCode(String phone) {
        var text = ArgumentCaptor.forClass(String.class);
        verify(sms, org.mockito.Mockito.atLeastOnce()).send(eq(phone), text.capture());
        return text.getAllValues().getLast().substring(0, 6);
    }

    static String credentials(String contact, String password) {
        return "{\"contact\":\"" + contact + "\",\"password\":\"" + password + "\"}";
    }

    long vehicle(String name, int stock) {
        return db.sql("""
                insert into vehicles (name, brand, category, model_year, price, deposit, stock)
                values (?, 'Test', 'SCOOTER', 2026, 1000000, 10000, ?) returning id""")
                .params(name, stock).query(Long.class).single();
    }

    int stock(long id) {
        return db.sql("select stock from vehicles where id = ?").param(id).query(Integer.class).single();
    }

    Reply webhook(String event, String orderId, String paymentId, long paise, String secret) {
        String body = """
                {"event":"%s","payload":{"payment":{"entity":{"id":"%s","order_id":"%s","amount":%d,"method":"upi","error_description":"Bank declined"}}}}"""
                .formatted(event, paymentId, orderId, paise);
        return sendWith(HttpRequest.newBuilder(uri("/api/webhooks/razorpay")).header("Content-Type", "application/json")
                .header("X-Razorpay-Signature", Hashing.hmacSha256(secret, body))
                .POST(HttpRequest.BodyPublishers.ofString(body)), HttpClient.newHttpClient());
    }

    // ---- Login

    @Test
    void codeLoginWorksOnceAndSessionEndsOnLogout() {
        Browser b = new Browser().login("asha@example.com");
        assertThat(b.get("/api/me").body().path("email").asString()).isEqualTo("asha@example.com");
        assertThat(b.get("/api/me").body().path("admin").asBoolean()).isFalse();
        assertThat(new Browser().post("/api/auth/verify",
                "{\"contact\":\"asha@example.com\",\"code\":\"" + sentCode("asha@example.com") + "\"}").status()).isEqualTo(400);
        assertThat(b.post("/api/auth/logout", "").status()).isEqualTo(204);
        assertThat(b.get("/api/me").status()).isEqualTo(204);
        assertThat(b.get("/api/cart").status()).isEqualTo(401);
    }

    @Test
    void codeStopsWorkingAfterFiveWrongTriesAndCannotBeResentAtOnce() {
        Browser b = new Browser();
        b.post("/api/auth/code", "{\"contact\":\"asha@example.com\"}");
        String right = sentCode("asha@example.com");
        String wrong = right.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 5; i++) {
            assertThat(b.post("/api/auth/verify", "{\"contact\":\"asha@example.com\",\"code\":\"" + wrong + "\"}").status()).isEqualTo(400);
        }
        assertThat(b.post("/api/auth/verify", "{\"contact\":\"asha@example.com\",\"code\":\"" + right + "\"}").status()).isEqualTo(400);
        assertThat(b.post("/api/auth/code", "{\"contact\":\"asha@example.com\"}").status()).isEqualTo(429);
    }

    @Test
    void expiredCodeIsRefused() {
        Browser b = new Browser();
        b.post("/api/auth/code", "{\"contact\":\"asha@example.com\"}");
        db.sql("update login_codes set expires_at = now() - interval '1 second'").update();
        assertThat(b.post("/api/auth/verify", "{\"contact\":\"asha@example.com\",\"code\":\"" + sentCode("asha@example.com") + "\"}").status())
                .isEqualTo(400);
    }

    @Test
    void requestsWithoutTheCsrfTokenAreRefused() {
        Reply r = sendWith(HttpRequest.newBuilder(uri("/api/auth/code")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"contact\":\"a@b.co\"}")), HttpClient.newHttpClient());
        assertThat(r.status()).isIn(401, 403);
        verify(mail, never()).send(any(), any(), any());
    }

    @Test
    void registeringWithAMobileNumberAllowsPasswordAndCodeLogin() {
        Browser b = new Browser();
        assertThat(b.post("/api/auth/code", "{\"contact\":\"98765 43210\"}").body().path("testCode").isNull()).isTrue();
        String code = textedCode("+919876543210");
        String form = "{\"contact\":\"9876543210\",\"code\":\"" + code + "\",\"name\":\"Asha\",\"password\":\"%s\"}";
        // A password that is too short does not use up the code.
        assertThat(b.post("/api/auth/verify", form.formatted("short")).status()).isEqualTo(400);
        assertThat(b.post("/api/auth/verify", form.formatted("correct horse")).status()).isEqualTo(200);
        JsonNode me = b.get("/api/me").body();
        assertThat(me.path("phone").asString()).isEqualTo("+919876543210");
        assertThat(me.path("name").asString()).isEqualTo("Asha");
        assertThat(me.path("hasPassword").asBoolean()).isTrue();
        assertThat(db.sql("select password_hash from users").query(String.class).single()).startsWith("$2").doesNotContain("horse");

        Browser again = new Browser();
        assertThat(again.post("/api/auth/password", credentials("+91 98765 43210", "wrong horse")).status()).isEqualTo(400);
        assertThat(again.get("/api/me").status()).isEqualTo(204);
        assertThat(again.post("/api/auth/password", credentials("+91 98765 43210", "correct horse")).status()).isEqualTo(200);
        assertThat(again.get("/api/me").body().path("name").asString()).isEqualTo("Asha");
        assertThat(db.sql("select count(*) from users").query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void passwordGuessingIsStoppedAndUnknownAccountsLookTheSame() {
        Browser b = new Browser().login("asha@example.com");
        // This account has no password yet, so no password may open it.
        Reply noPassword = new Browser().post("/api/auth/password", credentials("asha@example.com", "anything1"));
        Reply unknown = new Browser().post("/api/auth/password", credentials("nobody@example.com", "anything1"));
        assertThat(noPassword.status()).isEqualTo(400);
        assertThat(unknown.text()).isEqualTo(noPassword.text());
        for (int i = 0; i < 4; i++) {
            assertThat(b.post("/api/auth/password", credentials("asha@example.com", "guess" + i)).status()).isEqualTo(400);
        }
        assertThat(b.post("/api/auth/password", credentials("asha@example.com", "guess5")).status()).isEqualTo(429);
    }

    @Test
    void addingAContactNeedsItsCodeAndCannotTakeAnotherPersonsAccount() {
        new Browser().login("ravi@example.com");
        Browser b = new Browser();
        b.post("/api/auth/code", "{\"contact\":\"9876543210\"}");
        String proof = "{\"contact\":\"9876543210\",\"code\":\"" + textedCode("+919876543210") + "\"}";
        assertThat(b.call("PUT", "/api/account/contact", proof).status()).isEqualTo(401);
        assertThat(b.post("/api/auth/verify", proof).status()).isEqualTo(200);

        // Typing the admin's email without its code gives nothing.
        b.post("/api/auth/code", "{\"contact\":\"boss@example.com\"}");
        String real = sentCode("boss@example.com");
        String wrong = real.equals("000000") ? "000001" : "000000";
        String boss = "{\"contact\":\"boss@example.com\",\"code\":\"%s\"}";
        assertThat(b.call("PUT", "/api/account/contact", boss.formatted(wrong)).status()).isEqualTo(400);
        assertThat(b.get("/api/admin/overview").status()).isEqualTo(403);
        assertThat(b.call("PUT", "/api/account/contact", boss.formatted(real)).body().path("admin").asBoolean()).isTrue();
        assertThat(b.get("/api/admin/overview").status()).isEqualTo(200);

        db.sql("delete from login_codes").update();
        b.post("/api/auth/code", "{\"contact\":\"ravi@example.com\"}");
        assertThat(b.call("PUT", "/api/account/contact", "{\"contact\":\"ravi@example.com\",\"code\":\""
                + sentCode("ravi@example.com") + "\"}").status()).isEqualTo(409);
    }

    @Test
    void aCustomerWithOnlyAMobileNumberCanBook() {
        Browser b = new Browser();
        b.post("/api/auth/code", "{\"contact\":\"9876543210\"}");
        b.post("/api/auth/verify", "{\"contact\":\"9876543210\",\"code\":\"" + textedCode("+919876543210") + "\"}");
        String number = b.book(vehicle("Volt", 1)).path("number").asString();
        b.finishPayment(number, b.startPayment(number), "pay_1");
        assertThat(b.status(number)).isEqualTo("CONFIRMED");
        verify(mail, times(1)).send(eq("boss@example.com"), contains("New booking"), anyString());
        Browser admin = new Browser().login("boss@example.com");
        assertThat(admin.get("/api/admin/bookings.csv").text()).contains(number);
        assertThat(admin.get("/api/admin/customers").body().get(1).path("phone").asString()).isEqualTo("+919876543210");
    }

    // ---- Booking and payment

    @Test
    void successfulPaymentConfirmsTheBooking() {
        long suv = vehicle("SUV", 2);
        Browser b = new Browser().login("asha@example.com");
        JsonNode booking = b.book(suv);
        String number = booking.path("number").asString();
        assertThat(booking.path("depositTotal").asLong()).isEqualTo(10000);
        assertThat(stock(suv)).isEqualTo(1);

        String order = b.startPayment(number);
        assertThat(lastOrderRequest).contains("\"amount\":1000000").contains("\"currency\":\"INR\"").contains("Basic ");
        assertThat(b.finishPayment(number, order, "pay_1").status()).isEqualTo(200);
        // Razorpay reports the same payment again, twice.
        assertThat(webhook("payment.captured", order, "pay_1", 1000000, "hook-secret").status()).isEqualTo(200);
        assertThat(webhook("order.paid", order, "pay_1", 1000000, "hook-secret").status()).isEqualTo(200);

        assertThat(b.status(number)).isEqualTo("CONFIRMED");
        assertThat(stock(suv)).isEqualTo(1);
        assertThat(b.get("/api/cart").body().size()).isZero();
        assertThat(db.sql("select method from payments").query(String.class).list()).containsExactly("upi");
        verify(mail, times(1)).send(eq("asha@example.com"), contains("is confirmed"), anyString());
        verify(mail, times(1)).send(eq("boss@example.com"), contains("New booking"), anyString());
        assertThat(b.post("/api/bookings/" + number + "/pay", "").status()).isEqualTo(409);
    }

    @Test
    void wrongSignaturesNeverConfirmABooking() {
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(vehicle("SUV", 1)).path("number").asString();
        String order = b.startPayment(number);
        assertThat(b.post("/api/bookings/" + number + "/payment", "{\"paymentId\":\"pay_x\",\"signature\":\"abc\"}").status()).isEqualTo(400);
        assertThat(webhook("payment.captured", order, "pay_x", 1000000, "guess").status()).isEqualTo(401);
        assertThat(webhook("payment.captured", order, "pay_x", 100, "hook-secret").status()).isEqualTo(200);
        assertThat(b.post("/api/bookings/" + number + "/demo-payment", "{\"success\":true}").status()).isIn(404, 405);
        assertThat(b.status(number)).isEqualTo("PENDING_PAYMENT");
    }

    @Test
    void theCustomerCanPayTheFullPriceInsteadOfTheDeposit() {
        long suv = vehicle("SUV", 1);
        Browser b = new Browser().login("asha@example.com");
        b.call("PUT", "/api/cart/" + suv, "");
        assertThat(b.post("/api/bookings?plan=HALF", CONTACT).status()).isEqualTo(400);
        JsonNode booking = b.post("/api/bookings?plan=FULL", CONTACT).body();
        assertThat(booking.path("depositTotal").asLong()).isEqualTo(1000000);
        String number = booking.path("number").asString();
        String order = b.startPayment(number);
        assertThat(lastOrderRequest).contains("100000000");
        // The deposit alone does not confirm a booking that is to be paid in full.
        webhook("payment.captured", order, "pay_small", 1000000, "hook-secret");
        assertThat(b.status(number)).isEqualTo("PENDING_PAYMENT");
        b.finishPayment(number, order, "pay_full");
        assertThat(b.status(number)).isEqualTo("CONFIRMED");
        verify(mail).send(eq("asha@example.com"), contains("is confirmed"), contains("Paid in full: ₹10,00,000"));
    }

    @Test
    void failedPaymentKeepsTheCartAndCanBeRetried() {
        long suv = vehicle("SUV", 1);
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(suv).path("number").asString();
        String order = b.startPayment(number);
        assertThat(b.post("/api/bookings/" + number + "/payment-failed", "{\"paymentId\":\"pay_bad\",\"reason\":\"Card declined\"}").status()).isEqualTo(200);
        assertThat(webhook("payment.failed", order, "pay_bad", 1000000, "hook-secret").status()).isEqualTo(200);
        assertThat(webhook("payment.failed", order, "pay_bad_again", 1000000, "hook-secret").status()).isEqualTo(200);
        verify(mail, times(1)).send(eq("asha@example.com"), contains("Payment for booking"), contains("Reason: Card declined"));
        verify(mail, times(1)).send(eq("boss@example.com"), contains("Payment failed"), contains("Reason: Card declined"));
        assertThat(b.status(number)).isEqualTo("PENDING_PAYMENT");
        assertThat(b.get("/api/cart").body().size()).isEqualTo(1);
        assertThat(db.sql("select count(*) from payments where status = 'FAILED'").query(Long.class).single()).isEqualTo(2);

        assertThat(b.startPayment(number)).isEqualTo(order);
        b.finishPayment(number, order, "pay_good");
        assertThat(b.status(number)).isEqualTo("CONFIRMED");
        assertThat(stock(suv)).isZero();
    }

    @Test
    void gatewayOutageTellsTheCustomerAndCanBeRetried() {
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(vehicle("SUV", 1)).path("number").asString();
        razorpayDown = true;
        Reply r = b.post("/api/bookings/" + number + "/pay", "");
        assertThat(r.status()).isEqualTo(502);
        assertThat(r.body().path("detail").asString()).contains("No money was taken");
        razorpayDown = false;
        b.startPayment(number);
    }

    @Test
    void refusedKeysAreNotReportedAsAnOutage() {
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(vehicle("SUV", 1)).path("number").asString();
        keysRefused = true;
        Reply r = b.post("/api/bookings/" + number + "/pay", "");
        assertThat(r.status()).isEqualTo(502);
        assertThat(r.body().path("detail").asString()).contains("did not accept this store's keys");
    }

    @Test
    void aBookingStartedWithPretendPaymentsGetsARealOrder() {
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(vehicle("SUV", 1)).path("number").asString();
        db.sql("update bookings set provider_order_id = 'demo_old'").update();
        assertThat(b.startPayment(number)).startsWith("order_");
    }

    @Test
    void onlyOneOfManyCustomersGetsTheLastVehicle() throws Exception {
        long last = vehicle("Last one", 1);
        List<Browser> people = java.util.stream.IntStream.range(0, 4)
                .mapToObj(i -> new Browser().login("person" + i + "@example.com")).toList();
        people.forEach(p -> p.call("PUT", "/api/cart/" + last, ""));
        try (var pool = Executors.newFixedThreadPool(4)) {
            List<Callable<Integer>> tries = people.stream()
                    .map(p -> (Callable<Integer>) () -> p.post("/api/bookings", CONTACT).status()).toList();
            List<Integer> results = pool.invokeAll(tries).stream().map(f -> {
                try {
                    return f.get();
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }).toList();
            assertThat(results).containsOnlyOnce(200).contains(409);
        }
        assertThat(stock(last)).isZero();
    }

    @Test
    void holdEndsAndALatePaymentForASoldVehicleIsFlagged() {
        long suv = vehicle("SUV", 1);
        Browser asha = new Browser().login("asha@example.com");
        String first = asha.book(suv).path("number").asString();
        String order = asha.startPayment(first);
        db.sql("update bookings set hold_expires_at = now() - interval '1 second'").update();

        holdExpiry.run();
        assertThat(stock(suv)).isEqualTo(1);

        Browser ravi = new Browser().login("ravi@example.com");
        String second = ravi.book(suv).path("number").asString();
        assertThat(asha.status(first)).isEqualTo("EXPIRED");
        ravi.finishPayment(second, ravi.startPayment(second), "pay_ravi");

        assertThat(asha.post("/api/bookings/" + first + "/pay", "").status()).isEqualTo(409);
        webhook("payment.captured", order, "pay_late", 1000000, "hook-secret");
        assertThat(asha.status(first)).isEqualTo("CONFIRMED");
        assertThat(stock(suv)).isZero();
        assertThat(db.sql("select attention from bookings where number = ?").param(first).query(String.class).single())
                .contains("no longer in stock");
    }

    @Test
    void secondPaymentForTheSameBookingIsFlaggedForRefund() {
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(vehicle("SUV", 1)).path("number").asString();
        String order = b.startPayment(number);
        b.finishPayment(number, order, "pay_1");
        webhook("payment.captured", order, "pay_2", 1000000, "hook-secret");
        assertThat(db.sql("select attention from bookings").query(String.class).single()).contains("pay_2");
    }

    @Test
    void paymentsReportedAtTheSameMomentConfirmTheBookingOnce() throws Exception {
        long suv = vehicle("SUV", 5);
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(suv).path("number").asString();
        String order = b.startPayment(number);
        try (var pool = Executors.newFixedThreadPool(4)) {
            List<Callable<Integer>> reports = List.of("pay_1", "pay_1", "pay_2", "pay_1").stream()
                    .map(p -> (Callable<Integer>) () -> webhook("payment.captured", order, p, 1000000, "hook-secret").status()).toList();
            for (var f : pool.invokeAll(reports)) {
                assertThat(f.get()).isEqualTo(200);
            }
        }
        assertThat(b.status(number)).isEqualTo("CONFIRMED");
        assertThat(stock(suv)).isEqualTo(4);
        verify(mail, times(1)).send(eq("asha@example.com"), contains("is confirmed"), anyString());
        assertThat(db.sql("select attention from bookings").query(String.class).single()).contains("Paid twice");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "demo_old")
    void payPressedOnThreePhonesAtTheSameMomentGivesOneOrder(String earlierOrder) throws Exception {
        Browser b = new Browser().login("asha@example.com");
        String number = b.book(vehicle("SUV", 1)).path("number").asString();
        db.sql("update bookings set provider_order_id = ?").param(1, earlierOrder, java.sql.Types.VARCHAR).update();
        waitForAll = new CountDownLatch(3);
        Set<String> orders = new HashSet<>();
        try (var pool = Executors.newFixedThreadPool(3)) {
            for (var f : pool.invokeAll(Collections.<Callable<String>>nCopies(3, () -> b.startPayment(number)))) {
                orders.add(f.get());
            }
        }
        assertThat(waitForAll.getCount()).as("all three asked Razorpay at once").isZero();
        assertThat(orders).hasSize(1);
        assertThat(b.startPayment(number)).isIn(orders);
        assertThat(b.finishPayment(number, orders.iterator().next(), "pay_1").status()).isEqualTo(200);
        assertThat(b.status(number)).isEqualTo("CONFIRMED");
    }

    @Test
    void checkingOutAgainDoesNotHoldTwoVehicles() {
        long suv = vehicle("SUV", 3);
        Browser b = new Browser().login("asha@example.com");
        b.book(suv);
        b.post("/api/bookings", CONTACT);
        assertThat(stock(suv)).isEqualTo(2);
    }

    @Test
    void customersCannotSeeOrPayForEachOthersBookings() {
        Browser asha = new Browser().login("asha@example.com");
        String number = asha.book(vehicle("SUV", 1)).path("number").asString();
        Browser ravi = new Browser().login("ravi@example.com");
        assertThat(ravi.get("/api/bookings/" + number).status()).isEqualTo(404);
        assertThat(ravi.post("/api/bookings/" + number + "/pay", "").status()).isEqualTo(404);
    }

    @Test
    void contactDetailsAreChecked() {
        Browser b = new Browser().login("asha@example.com");
        Reply r = b.post("/api/bookings", CONTACT.replace("9876543210", "123").replace("411001", "0"));
        assertThat(r.status()).isEqualTo(400);
        assertThat(r.body().path("detail").asString()).contains("10-digit").contains("PIN");
    }

    // ---- Admin

    static final String VEHICLE = """
            {"name":"New SUV","brand":"Test","tagline":"Easy to ride","category":"MOTORCYCLE","modelYear":2026,
             "kmDriven":0,"colour":"Red","description":"","price":900000,"deposit":10000,"stock":1,"rangeKm":120,"topSpeed":75,"batteryKwh":3.2,"chargeHours":4.5}""";

    @Test
    void onlyAdminsReachTheDashboard() {
        assertThat(new Browser().get("/api/admin/overview").status()).isEqualTo(401);
        Browser customer = new Browser().login("asha@example.com");
        assertThat(customer.get("/api/admin/bookings").status()).isEqualTo(403);
        assertThat(customer.post("/api/admin/vehicles", VEHICLE).status()).isEqualTo(403);
        assertThat(new Browser().login("boss@example.com").get("/api/admin/overview").status()).isEqualTo(200);
    }

    static final String FIRST_ADMIN = "111111111";

    Browser loginByPhone(String typed, String stored) {
        Browser b = new Browser();
        assertThat(b.post("/api/auth/code", "{\"contact\":\"" + typed + "\"}").status()).isEqualTo(200);
        assertThat(b.post("/api/auth/verify", withCode(typed, textedCode(stored))).status()).isEqualTo(200);
        b.get("/api/me");
        return b;
    }

    static String withCode(String contact, String code) {
        return "{\"contact\":\"" + contact + "\",\"code\":\"" + code + "\"}";
    }

    Reply changeAdminPhone(Browser b, String phone) {
        db.sql("delete from login_codes").update();
        b.post("/api/auth/code", "{\"contact\":\"" + phone + "\"}");
        return b.call("PUT", "/api/admin/settings/admin-phone", withCode(phone, textedCode("+91" + phone)));
    }

    @Test
    void theAdminNumberOpensTheDashboardAndOtherMadeUpNumbersAreRefused() {
        Browser admin = loginByPhone(FIRST_ADMIN, "+91" + FIRST_ADMIN);
        assertThat(admin.get("/api/me").body().path("admin").asBoolean()).isTrue();
        assertThat(admin.get("/api/admin/settings").body().path("adminPhone").asString()).isEqualTo("+91" + FIRST_ADMIN);
        for (String other : List.of("222222222", "11111111", "5876543210", "+", "-")) {
            assertThat(new Browser().post("/api/auth/code", "{\"contact\":\"" + other + "\"}").status()).as(other).isEqualTo(400);
        }
    }

    @Test
    void tenOnesMeanTheSameAdminAsNine() {
        Browser admin = loginByPhone("1111111111", "+91" + FIRST_ADMIN);
        assertThat(admin.get("/api/admin/overview").status()).isEqualTo(200);
        assertThat(admin.get("/api/me").body().path("phone").asString()).isEqualTo("+91" + FIRST_ADMIN);
    }

    @Test
    void aMobileNumberCanBeWrittenInAnyUsualWay() {
        for (String typed : List.of("9876543210", "98765 43210", "987 654 3210", "09876543210", "919876543210", "+91 98765 43210",
                "+91-98765-43210", " 9876543210 ", "9198765432")) {
            db.sql("delete from login_codes").update();
            assertThat(new Browser().post("/api/auth/code", "{\"contact\":\"" + typed + "\"}").status()).as(typed).isEqualTo(200);
            assertThat(db.sql("select contact from login_codes").query(String.class).single()).as(typed)
                    .isEqualTo(typed.equals("9198765432") ? "+919198765432" : "+919876543210");
        }
    }

    @Test
    void changingTheAdminNumberMovesTheAdminAccountToIt() {
        Browser admin = loginByPhone(FIRST_ADMIN, "+91" + FIRST_ADMIN);
        assertThat(admin.call("PUT", "/api/admin/settings/admin-phone", withCode("9876543210", "000000")).status()).isEqualTo(400);
        assertThat(admin.get("/api/admin/settings").body().path("adminPhone").asString()).isEqualTo("+91" + FIRST_ADMIN);

        assertThat(changeAdminPhone(admin, "9876543210").body().path("adminPhone").asString()).isEqualTo("+919876543210");
        assertThat(admin.get("/api/me").body().path("phone").asString()).isEqualTo("+919876543210");
        assertThat(admin.get("/api/admin/overview").status()).isEqualTo(200);
        assertThat(db.sql("select count(*) from users").query(Long.class).single()).isEqualTo(1);

        // The old number can still log in, as an ordinary customer.
        assertThat(loginByPhone(FIRST_ADMIN, "+91" + FIRST_ADMIN).get("/api/admin/overview").status()).isEqualTo(403);
        // My account must not leave the store without an admin.
        db.sql("delete from login_codes").update();
        admin.post("/api/auth/code", "{\"contact\":\"9000000001\"}");
        assertThat(admin.call("PUT", "/api/account/contact", withCode("9000000001", textedCode("+919000000001"))).status()).isEqualTo(400);
        assertThat(admin.get("/api/admin/overview").status()).isEqualTo(200);
    }

    @Test
    void aNumberThatAlreadyHasAnAccountBecomesTheAdminAndTheOldAdminLosesAccessAtOnce() {
        Browser customer = loginByPhone("9876543210", "+919876543210");
        assertThat(customer.get("/api/admin/settings").status()).isEqualTo(403);
        assertThat(changeAdminPhone(customer, "9876543210").status()).isEqualTo(403);

        Browser admin = loginByPhone(FIRST_ADMIN, "+91" + FIRST_ADMIN);
        assertThat(changeAdminPhone(admin, "9876543210").status()).isEqualTo(200);
        assertThat(admin.get("/api/admin/overview").status()).isEqualTo(403);
        assertThat(admin.get("/api/me").body().path("admin").asBoolean()).isFalse();
        assertThat(customer.get("/api/admin/overview").status()).isEqualTo(200);
        assertThat(customer.get("/api/me").body().path("admin").asBoolean()).isTrue();
    }

    @Test
    void adminManagesVehiclesAndPhotos() throws Exception {
        Browser admin = new Browser().login("boss@example.com");
        long id = admin.post("/api/admin/vehicles", VEHICLE).body().path("id").asLong();
        assertThat(admin.call("PUT", "/api/admin/vehicles/" + id, VEHICLE.replace("900000", "850000")).body().path("price").asLong()).isEqualTo(850000);
        JsonNode saved = admin.get("/api/vehicles/" + id).body();
        assertThat(saved.path("rangeKm").asInt()).isEqualTo(120);
        assertThat(saved.path("batteryKwh").asDouble()).isEqualTo(3.2);
        assertThat(admin.post("/api/admin/vehicles", VEHICLE.replace("120", "-1")).status()).isEqualTo(400);
        assertThat(admin.post("/api/admin/vehicles", VEHICLE.replace("\"deposit\":10000", "\"deposit\":9000000")).status()).isEqualTo(400);

        byte[] png = new byte[64];
        System.arraycopy(new byte[] {(byte) 0x89, 'P', 'N', 'G'}, 0, png, 0, 4);
        Reply uploaded = upload(admin, id, png);
        assertThat(uploaded.status()).as(uploaded.text()).isEqualTo(200);
        long image = uploaded.body().path("imageIds").get(0).asLong();
        Reply photo = new Browser().get("/api/images/" + image);
        assertThat(photo.raw().body()).isEqualTo(png);
        assertThat(photo.raw().headers().firstValue("Content-Type")).contains("image/png");
        assertThat(upload(admin, id, "<svg onload=alert(1)>".getBytes()).status()).isEqualTo(400);

        assertThat(admin.call("DELETE", "/api/admin/vehicles/" + id, "").status()).isEqualTo(200);
        assertThat(admin.get("/api/vehicles/" + id).status()).isEqualTo(404);
        assertThat(admin.get("/api/vehicles").body().size()).isZero();
    }

    Reply upload(Browser b, long id, byte[] data) throws Exception {
        var body = new java.io.ByteArrayOutputStream();
        body.write("--x\r\nContent-Disposition: form-data; name=\"file\"; filename=\"a.png\"\r\n\r\n".getBytes());
        body.write(data);
        body.write("\r\n--x--\r\n".getBytes());
        String token = b.cookies.getCookieStore().getCookies().stream().filter(c -> c.getName().equals("XSRF-TOKEN")).findFirst().orElseThrow().getValue();
        return send(HttpRequest.newBuilder(uri("/api/admin/vehicles/" + id + "/images"))
                .header("Content-Type", "multipart/form-data; boundary=x").header("X-XSRF-TOKEN", token)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())), b.http);
    }

    @Test
    void adminSeesCartsBookingsPaymentsAndExports() {
        long suv = vehicle("SUV", 3);
        long idle = vehicle("Idle", 3);
        new Browser().login("ravi@example.com").call("PUT", "/api/cart/" + suv, "");
        Browser asha = new Browser().login("asha@example.com");
        String number = asha.book(suv).path("number").asString();

        Browser admin = new Browser().login("boss@example.com");
        JsonNode carts = admin.get("/api/admin/carts").body();
        assertThat(carts.get(0).path("people").asLong()).isEqualTo(2);
        assertThat(carts.get(1).path("vehicleId").asLong()).isEqualTo(idle);
        assertThat(carts.get(1).path("people").asLong()).isZero();

        asha.finishPayment(number, asha.startPayment(number), "pay_1");
        JsonNode overview = admin.get("/api/admin/overview").body();
        assertThat(overview.path("totals").path("depositsToday").asLong()).isEqualTo(10000);
        assertThat(overview.path("totals").path("peopleWithCarts").asLong()).isEqualTo(1);
        assertThat(overview.path("topVehicles").get(0).path("vehicleName").asString()).isEqualTo("Test SUV");
        assertThat(admin.get("/api/admin/payments").body().get(0).path("paymentId").asString()).isEqualTo("pay_1");
        assertThat(admin.get("/api/admin/customers").body().size()).isEqualTo(3);
        assertThat(admin.get("/api/admin/bookings.csv").text()).contains(number).contains("\"990000\"");

        assertThat(stock(suv)).isEqualTo(2);
        assertThat(admin.call("PUT", "/api/admin/bookings/" + number + "/status", "{\"status\":\"READY\"}").status()).isEqualTo(200);
        assertThat(admin.call("PUT", "/api/admin/bookings/" + number + "/status", "{\"status\":\"CANCELLED\"}").status()).isEqualTo(200);
        assertThat(stock(suv)).isEqualTo(3);
        assertThat(admin.call("PUT", "/api/admin/bookings/" + number + "/status", "{\"status\":\"READY\"}").status()).isEqualTo(409);
    }

    @Test
    void enquiriesReachTheAdminAndAreLimited() {
        long suv = vehicle("SUV", 1);
        Browser guest = new Browser();
        String enquiry = "{\"vehicleId\":" + suv + ",\"name\":\"Ravi\",\"phone\":\"+91 98765 43210\",\"message\":\"Test drive?\"}";
        for (int i = 0; i < 5; i++) {
            Reply r = guest.post("/api/enquiries", enquiry);
            assertThat(r.status()).as(r.text()).isEqualTo(200);
        }
        assertThat(guest.post("/api/enquiries", enquiry).status()).isEqualTo(429);
        Browser admin = new Browser().login("boss@example.com");
        JsonNode first = admin.get("/api/admin/enquiries").body().get(0);
        assertThat(first.path("vehicleName").asString()).isEqualTo("Test SUV");
        assertThat(admin.call("PUT", "/api/admin/enquiries/" + first.path("id").asLong() + "/status", "{\"status\":\"CLOSED\"}").status()).isEqualTo(200);
        assertThat(admin.get("/api/admin/overview").body().path("totals").path("newEnquiries").asLong()).isEqualTo(4);
    }

    @Test
    void interestFormReachesTheAdmin() {
        long bike = vehicle("Bike", 1);
        String form = "{\"vehicleId\":" + bike + ",\"name\":\"Asha\",\"phone\":\"9876543210\",\"pincode\":\"%s\"}";
        Browser b = new Browser();
        assertThat(b.post("/api/enquiries/interest", form.formatted("12")).status()).isEqualTo(400);
        assertThat(b.post("/api/enquiries/interest", form.formatted("411001")).status()).isEqualTo(200);
        assertThat(b.post("/api/enquiries/interest", form.formatted("411001").replace("" + bike + ",\"n", "null,\"n")).status()).isEqualTo(200);
        JsonNode rows = new Browser().login("boss@example.com").get("/api/admin/enquiries").body();
        assertThat(rows.get(0).path("vehicleName").isNull()).isTrue();
        assertThat(rows.get(1).path("kind").asString()).isEqualTo("INTEREST");
        assertThat(rows.get(1).path("pincode").asString()).isEqualTo("411001");
    }

    @Test
    void onlyScootersAndBikesCanBeAdded() {
        Browser admin = new Browser().login("boss@example.com");
        assertThat(admin.post("/api/admin/vehicles", VEHICLE.replace("MOTORCYCLE", "SUV")).status()).isEqualTo(400);
        assertThat(admin.post("/api/admin/vehicles", VEHICLE).body().path("tagline").asString()).isEqualTo("Easy to ride");
    }

    // ---- Settings of the dashboard

    Browser admin() {
        Browser admin = new Browser().login("boss@example.com");
        assertThat(admin.get("/api/me").body().path("admin").asBoolean()).isTrue();
        return admin;
    }

    Reply loginWays(Browser b, String choice) {
        return b.call("PUT", "/api/admin/settings/login-ways", "{\"loginWays\":\"" + choice + "\"}");
    }

    @Test
    void adminChoosesWhetherPeopleLogInByEmailOrMobile() {
        Browser admin = admin();
        // The admin has no mobile number yet, and would be locked out.
        assertThat(loginWays(admin, "MOBILE").body().path("detail").asString()).contains("Add your mobile number");
        assertThat(loginWays(admin, "EMAIL").body().path("loginWays").asString()).isEqualTo("EMAIL");

        Browser visitor = new Browser();
        assertThat(visitor.get("/api/config").body().path("loginWays").toString()).contains("\"mobile\":false", "\"email\":true");
        Reply refused = visitor.post("/api/auth/code", "{\"contact\":\"9876543210\"}");
        assertThat(refused.status()).isEqualTo(400);
        assertThat(refused.body().path("detail").asString()).isEqualTo("Please log in with your email.");
        assertThat(visitor.post("/api/auth/password", credentials("9876543210", "any password")).status()).isEqualTo(400);

        // Someone who is logged in can still add a mobile number, and then the admin may choose it.
        assertThat(admin.post("/api/auth/code", "{\"contact\":\"9876543210\"}").status()).isEqualTo(200);
        assertThat(admin.call("PUT", "/api/account/contact",
                "{\"contact\":\"9876543210\",\"code\":\"" + textedCode("+919876543210") + "\"}").status()).isEqualTo(200);
        assertThat(loginWays(admin, "MOBILE").status()).isEqualTo(200);
        assertThat(visitor.post("/api/auth/code", "{\"contact\":\"asha@example.com\"}").body().path("detail").asString())
                .isEqualTo("Please log in with your mobile number.");
        assertThat(loginWays(admin, "BOTH").status()).isEqualTo(200);
        assertThat(visitor.post("/api/auth/code", "{\"contact\":\"asha@example.com\"}").status()).isEqualTo(200);
    }

    @Test
    void onlyAnAdminChangesSettings() {
        Browser customer = new Browser().login("asha@example.com");
        assertThat(loginWays(customer, "EMAIL").status()).isEqualTo(403);
        assertThat(customer.get("/api/admin/settings/email").status()).isEqualTo(403);
        assertThat(customer.call("PUT", "/api/admin/settings/links", "{\"links\":[]}").status()).isEqualTo(403);
    }

    @Test
    void adminManagesTheSocialPages() {
        Browser admin = admin();
        Reply saved = admin.call("PUT", "/api/admin/settings/links", """
                {"links":[{"name":"Facebook","url":"www.facebook.com/maitra"},{"name":"YouTube","url":"http://youtube.com/@maitra"}]}""");
        assertThat(saved.status()).as(saved.text()).isEqualTo(200);
        var links = new Browser().get("/api/config").body().path("links");
        assertThat(links.size()).isEqualTo(2);
        assertThat(links.path(0).path("url").asString()).isEqualTo("https://www.facebook.com/maitra");
        assertThat(links.path(1).path("url").asString()).isEqualTo("https://youtube.com/@maitra");
        for (String bad : List.of("javascript:alert(1)", "maitra", "https://", "")) {
            assertThat(admin.call("PUT", "/api/admin/settings/links",
                    "{\"links\":[{\"name\":\"X\",\"url\":\"" + bad + "\"}]}").status()).as(bad).isEqualTo(400);
        }
        assertThat(new Browser().get("/api/config").body().path("links").size()).isEqualTo(2);
    }

    // ---- Collecting at the store, and first logins

    @Test
    void aCustomerWhoCollectsAtTheStoreGivesNoAddress() {
        Browser b = new Browser().login("asha@example.com");
        assertThat(b.call("PUT", "/api/cart/" + vehicle("SUV", 1), "").status()).isEqualTo(200);
        Reply noAddress = b.post("/api/bookings", "{\"name\":\"Asha\",\"phone\":\"9876543210\"}");
        assertThat(noAddress.status()).isEqualTo(400);
        assertThat(noAddress.body().path("detail").asString()).contains("Enter your address.", "Enter your PIN code.");

        Reply r = b.post("/api/bookings", "{\"name\":\"Asha\",\"phone\":\"91 98765 43210\",\"atStore\":true,\"address\":\"ignored\"}");
        assertThat(r.status()).as(r.text()).isEqualTo(200);
        assertThat(r.body().path("atStore").asBoolean()).isTrue();
        assertThat(r.body().path("address").isNull()).isTrue();
        assertThat(r.body().path("phone").asString()).isEqualTo("9876543210");
        String number = r.body().path("number").asString();
        b.finishPayment(number, b.startPayment(number), "pay_store");
        verify(mail).send(eq("asha@example.com"), contains("is confirmed"), contains("collect it at the store"));
        verify(mail).send(eq("boss@example.com"), contains("New booking"), contains("Collects at the store"));
        Browser admin = admin();
        assertThat(admin.get("/api/admin/bookings").text()).contains("\"atStore\":true");
        assertThat(admin.get("/api/admin/bookings.csv").text()).contains("\"At store\"", "\"Yes\"");
    }

    @Test
    void onlyTheFirstLoginMakesANewcomer() {
        assertThat(new Browser().login("asha@example.com").get("/api/me").body().path("newcomer").asBoolean()).isTrue();
        db.sql("update login_codes set created_at = created_at - interval '2 minutes'").update();
        assertThat(new Browser().login("asha@example.com").get("/api/me").body().path("newcomer").asBoolean()).isFalse();
    }

    // ---- Payments that an admin asks for

    Reply ask(Browser admin, long vehicle, String phone, String email, long amount) {
        return admin.post("/api/admin/requests", """
                {"name":"Ravi Chandrasekharan Venkataraman","phone":"%s","email":"%s","vehicleId":%d,"amount":%d,"payMethod":"UPI"}""".formatted(phone, email, vehicle, amount));
    }

    /** Pays through the link, as a visitor who is not logged in. */
    Reply payByLink(String token, String paymentId) {
        Browser visitor = new Browser();
        Reply started = visitor.post("/api/pay/" + token + "/pay", "");
        assertThat(started.status()).as(started.text()).isEqualTo(200);
        assertThat(started.body().path("payMethod").asString()).isEqualTo("UPI");
        return visitor.post("/api/pay/" + token + "/payment", "{\"paymentId\":\"" + paymentId + "\",\"signature\":\""
                + Hashing.hmacSha256("key-secret", started.body().path("orderId").asString() + "|" + paymentId) + "\"}");
    }

    @Test
    void aCustomerPaysThroughTheLinkOfAnAdminAndIsRegistered() {
        Browser admin = admin();
        long scooter = vehicle("Scooter", 2);
        JsonNode request = ask(admin, scooter, "919876543210", " Ravi@Example.com ", 25000).body();
        String number = request.path("number").asString();
        String token = request.path("payToken").asString();
        assertThat(request.path("phone").asString()).isEqualTo("9876543210");
        assertThat(stock(scooter)).isEqualTo(1);
        assertThat(db.sql("select count(*) from users").query(Long.class).single()).isEqualTo(1);
        assertThat(db.sql("select hold_expires_at > now() + interval '23 hours' from bookings").query(Boolean.class).single()).isTrue();

        Reply page = new Browser().get("/api/pay/" + token);
        assertThat(page.body().path("depositTotal").asLong()).isEqualTo(25000);
        assertThat(page.text()).doesNotContain("9876543210", "ravi@example.com");
        assertThat(new Browser().get("/api/pay/wrong").status()).isEqualTo(404);
        assertThat(new Browser().get("/api/bookings/" + number).status()).isEqualTo(401);

        Browser visitor = new Browser();
        visitor.post("/api/pay/" + token + "/pay", "");
        // Starting to pay must not shorten the day.
        assertThat(db.sql("select hold_expires_at > now() + interval '23 hours' from bookings").query(Boolean.class).single()).isTrue();
        assertThat(visitor.post("/api/pay/" + token + "/payment", "{\"paymentId\":\"pay_x\",\"signature\":\"wrong\"}").status()).isEqualTo(400);
        assertThat(payByLink(token, "pay_link").status()).isEqualTo(200);

        assertThat(admin.get("/api/admin/requests/" + number).body().path("status").asString()).isEqualTo("CONFIRMED");
        assertThat(stock(scooter)).isEqualTo(1);
        verify(mail).send(eq("ravi@example.com"), contains("is confirmed"), anyString());
        assertThat(admin.get("/api/admin/customers").text()).contains("+919876543210", "\"lastLoginAt\":null");
        assertThat(new Browser().post("/api/pay/" + token + "/pay", "").status()).isEqualTo(409);

        // The customer finds the booking after logging in, with either contact, and is no admin.
        Browser ravi = loginByPhone("9876543210", "+919876543210");
        assertThat(ravi.get("/api/bookings").body().get(0).path("number").asString()).isEqualTo(number);
        assertThat(new Browser().login("ravi@example.com").get("/api/bookings").body().size()).isEqualTo(1);
        assertThat(ravi.get("/api/me").body().path("admin").asBoolean()).isFalse();
    }

    @Test
    void aRequestForAKnownCustomerJoinsTheirAccount() {
        loginByPhone("9876543210", "+919876543210");
        Browser admin = admin();
        String token = ask(admin, vehicle("Scooter", 1), "9876543210", "", 5000).body().path("payToken").asString();
        assertThat(payByLink(token, "pay_1").status()).isEqualTo(200);
        assertThat(db.sql("select count(*) from users").query(Long.class).single()).isEqualTo(2);
        assertThat(admin.get("/api/admin/customers").text()).contains("\"bookings\":1");
    }

    @Test
    void aRequestIsCheckedAndCanBeCancelled() {
        Browser admin = admin();
        long scooter = vehicle("Scooter", 1);
        assertThat(ask(admin, scooter, "123", "", 5000).status()).isEqualTo(400);
        assertThat(ask(admin, scooter, "9876543210", "", 0).status()).isEqualTo(400);
        assertThat(ask(admin, scooter, "9876543210", "", 1000001).status()).isEqualTo(400);
        assertThat(ask(admin, scooter, "9876543210", "boss@example.com", 5000).body().path("detail").asString()).contains("admin's");
        assertThat(stock(scooter)).isEqualTo(1);

        JsonNode request = ask(admin, scooter, "9876543210", "", 5000).body();
        assertThat(ask(admin, scooter, "9876543211", "", 5000).status()).isEqualTo(409);
        assertThat(admin.post("/api/admin/requests/" + request.path("number").asString() + "/send", "{\"via\":\"EMAIL\"}").status()).isEqualTo(400);
        assertThat(admin.call("DELETE", "/api/admin/requests/" + request.path("number").asString(), "").status()).isEqualTo(200);
        assertThat(stock(scooter)).isEqualTo(1);
        assertThat(new Browser().post("/api/pay/" + request.path("payToken").asString() + "/pay", "").status()).isEqualTo(409);

        Browser customer = new Browser().login("asha@example.com");
        assertThat(ask(customer, scooter, "9876543210", "", 5000).status()).isEqualTo(403);
        assertThat(customer.get("/api/admin/requests").status()).isEqualTo(403);
    }

    /** The link that a customer gets, taken from the message. */
    record Link(String token, String otp, String via) {
        static Link in(String text) {
            var m = java.util.regex.Pattern.compile("/pay-link/(\\S+)\\?otp=(\\d{6})&via=(\\w+)").matcher(text);
            assertThat(m.find()).as(text).isTrue();
            assertThat(text).contains("Your OTP is " + m.group(2));
            return new Link(m.group(1), m.group(2), m.group(3).toUpperCase());
        }

        Reply open(Browser b) {
            return open(b, otp);
        }

        Reply open(Browser b, String code) {
            Reply r = b.post("/api/pay-link/" + token + "/login", "{\"otp\":\"" + code + "\",\"via\":\"" + via + "\"}");
            b.get("/api/me");
            return r;
        }
    }

    Link whatsApp(Browser admin, String number) {
        Reply r = admin.post("/api/admin/requests/" + number + "/send", "{\"via\":\"WHATSAPP\"}");
        assertThat(r.status()).as(r.text()).isEqualTo(200);
        String address = r.body().path("openToSend").asString();
        assertThat(address).startsWith("https://wa.me/919876543210?text=").doesNotContain("+");
        return Link.in(java.net.URLDecoder.decode(address, StandardCharsets.UTF_8));
    }

    Link email(Browser admin, String number, String to) {
        assertThat(admin.post("/api/admin/requests/" + number + "/send", "{\"via\":\"EMAIL\"}").status()).isEqualTo(200);
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mail).send(eq(to), contains("to book your"), text.capture());
        return Link.in(text.getValue());
    }

    @Test
    void theLinkInAMessageRegistersTheCustomerAndLogsThemIn() {
        Browser admin = admin();
        JsonNode request = ask(admin, vehicle("Scooter", 1), "9876543210", "ravi@example.com", 25000).body();
        String number = request.path("number").asString();
        Link link = whatsApp(admin, number);
        // The link of the QR code needs no login, so the message must not give it away.
        assertThat(link.token()).isNotEqualTo(request.path("payToken").asString());
        assertThat(new Browser().get("/api/pay/" + link.token()).status()).isEqualTo(404);

        Browser ravi = new Browser();
        assertThat(link.open(ravi, "000000".equals(link.otp()) ? "111111" : "000000").status()).isEqualTo(400);
        assertThat(ravi.get("/api/bookings").status()).isEqualTo(401);
        assertThat(link.open(ravi).body().path("number").asString()).isEqualTo(number);
        JsonNode me = ravi.get("/api/me").body();
        assertThat(me.path("phone").asString()).isEqualTo("+919876543210");
        assertThat(me.path("email").asString()).isEqualTo("ravi@example.com");
        assertThat(me.path("admin").asBoolean()).isFalse();
        // The code works once.
        assertThat(link.open(new Browser()).status()).isEqualTo(400);

        // An order of their own does not end the booking that the admin made.
        ravi.book(vehicle("Bike", 1));
        assertThat(ravi.get("/api/bookings/" + number).body().path("status").asString()).isEqualTo("PENDING_PAYMENT");
        assertThat(ravi.post("/api/bookings/" + number + "/pay", "").body().path("payMethod").asString()).isEqualTo("UPI");

        // The email leads to the same account, and has a code of its own.
        Browser byEmail = new Browser();
        assertThat(email(admin, number, "ravi@example.com").open(byEmail).status()).isEqualTo(200);
        assertThat(byEmail.get("/api/bookings").body().size()).isEqualTo(2);
        assertThat(db.sql("select count(*) from users").query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void aPasswordSetAfterTheLinkStaysInTheSameAccountWithTheEmailThatProvedIt() {
        new Browser().login("taken@example.com");
        Browser admin = admin();
        String number = ask(admin, vehicle("Scooter", 1), "9876543210", "", 25000).body().path("number").asString();
        Browser ravi = new Browser();
        whatsApp(admin, number).open(ravi);
        long accounts = db.sql("select count(*) from users").query(Long.class).single();

        assertThat(ravi.setPassword("taken@example.com", "green mango").status()).isEqualTo(409);
        assertThat(ravi.setPassword("ravi@example.com", "green mango").status()).isEqualTo(200);
        JsonNode me = ravi.get("/api/me").body();
        assertThat(me.path("phone").asString()).isEqualTo("+919876543210");
        assertThat(me.path("email").asString()).isEqualTo("ravi@example.com");
        assertThat(me.path("hasPassword").asBoolean()).isTrue();

        for (String contact : List.of("ravi@example.com", "9876543210")) {
            Browser later = new Browser();
            assertThat(later.post("/api/auth/password", credentials(contact, "green mango")).status()).isEqualTo(200);
            assertThat(later.get("/api/bookings").body().get(0).path("number").asString()).isEqualTo(number);
        }
        assertThat(db.sql("select count(*) from users").query(Long.class).single()).isEqualTo(accounts);
    }

    @Test
    void theLinkInAMessageStopsAfterTenMinutesOrWhenANewOneIsSent() {
        Browser admin = admin();
        String number = ask(admin, vehicle("Scooter", 1), "9876543210", "", 5000).body().path("number").asString();
        Link first = whatsApp(admin, number);
        Link second = whatsApp(admin, number);
        if (!first.otp().equals(second.otp())) {
            assertThat(first.open(new Browser()).status()).isEqualTo(400);
        }
        assertThat(db.sql("select bool_and(expires_at between now() + interval '9 minutes' and now() + interval '10 minutes') from login_codes where ip = 'admin'")
                .query(Boolean.class).single()).isTrue();
        db.sql("update login_codes set expires_at = now() - interval '1 second'").update();
        assertThat(second.open(new Browser()).body().path("detail").asString()).contains("expired");

        Link third = whatsApp(admin, number);
        admin.call("DELETE", "/api/admin/requests/" + number, "");
        assertThat(third.open(new Browser()).status()).isEqualTo(409);
        assertThat(admin.post("/api/admin/requests/" + number + "/send", "{\"via\":\"WHATSAPP\"}").status()).isEqualTo(409);
    }

    @Test
    void aWrongEmailInARequestDoesNotOpenSomeoneElsesAccount() {
        loginByPhone("9876543210", "+919876543210");
        Browser admin = admin();
        String number = ask(admin, vehicle("Scooter", 1), "9876543210", "stranger@example.com", 5000).body().path("number").asString();
        Browser stranger = new Browser();
        assertThat(email(admin, number, "stranger@example.com").open(stranger).status()).isEqualTo(200);
        assertThat(stranger.get("/api/me").body().path("phone").isNull()).isTrue();

        // An admin's own account never opens through a link.
        db.sql("update users set phone = '+919876543211' where email = 'boss@example.com'").update();
        String other = ask(admin, vehicle("Bike", 1), "9876543211", "", 5000).body().path("number").asString();
        Reply r = admin.post("/api/admin/requests/" + other + "/send", "{\"via\":\"WHATSAPP\"}");
        Reply opened = Link.in(java.net.URLDecoder.decode(r.body().path("openToSend").asString(), StandardCharsets.UTF_8)).open(new Browser());
        assertThat(opened.body().path("detail").asString()).contains("admin's account");
    }
}
