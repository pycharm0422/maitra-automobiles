package in.maitraautomobiles.store.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import in.maitraautomobiles.store.common.ApiException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Sends real email to a small stand-in for Gmail's server, which knows one address and one app password. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${TEST_DB_NAME:maitra_test}",
        "app.secret=test-secret-test-secret-test-secret-1234", "app.seed-samples=false", "app.mail.mode=log",
        "app.mail.gmail-address=", "app.mail.gmail-app-password=",
        "app.rabbitmq-url=", "app.daily-report-cron=-"})
@ActiveProfiles("test")
class GmailTest {
    static final String RIGHT = "abcdefghijklmnop";
    static final List<String> RECEIVED = new CopyOnWriteArrayList<>();
    static final ServerSocket GMAIL = startGmail();

    @DynamicPropertySource
    static void gmail(DynamicPropertyRegistry r) {
        r.add("app.mail.gmail-server", () -> "smtp://localhost:" + GMAIL.getLocalPort());
    }

    @Autowired AdminEmailController dashboard;
    @Autowired EmailSender mail;
    @Autowired JdbcClient db;

    @BeforeEach
    void clean() {
        db.sql("delete from store_settings").update();
        RECEIVED.clear();
    }

    @Test
    void emailGoesOutFromTheGmailAccountOfTheDashboard() {
        dashboard.change(new AdminEmailController.Input(" Store@Gmail.com ", "abcd efgh ijkl mnop"));
        assertThat(RECEIVED).singleElement().asString().contains("To: store@gmail.com");
        assertThat(dashboard.view().address()).isEqualTo("store@gmail.com");

        mail.send("asha@example.com", "123456 is your login code", "Deposit paid: ₹5,000");
        assertThat(RECEIVED.getLast()).contains("From: Maitra Automobiles <store@gmail.com>", "To: asha@example.com", "123456 is your login code");
    }

    @Test
    void aRefusedPasswordChangesNothing() {
        assertThatThrownBy(() -> dashboard.change(new AdminEmailController.Input("store@gmail.com", "my normal password")))
                .isInstanceOf(ApiException.class).hasMessageContaining("nothing was changed");
        assertThat(dashboard.view().address()).isEmpty();
        assertThat(db.sql("select count(*) from store_settings").query(Integer.class).single()).isZero();
    }

    @Test
    void theStoredPasswordIsLockedAndKeptUntilRemoved() {
        dashboard.change(new AdminEmailController.Input("store@gmail.com", RIGHT));
        assertThat(db.sql("select string_agg(value, ' ') from store_settings").query(String.class).single()).doesNotContain(RIGHT);
        // An empty password keeps the old one, but only for the same address.
        dashboard.change(new AdminEmailController.Input("store@gmail.com", ""));
        assertThatThrownBy(() -> dashboard.change(new AdminEmailController.Input("other@gmail.com", "")))
                .hasMessageContaining("Enter the app password");
        assertThat(dashboard.remove().address()).isEmpty();
        RECEIVED.clear();
        mail.send("asha@example.com", "Hello", "Text");
        assertThat(RECEIVED).isEmpty();
    }

    static ServerSocket startGmail() {
        try {
            var server = new ServerSocket(0);
            Thread.ofVirtual().start(() -> {
                while (true) {
                    try (Socket s = server.accept()) {
                        talk(s);
                    } catch (IOException e) {
                        // The next connection is a new try.
                    }
                }
            });
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static void talk(Socket s) throws IOException {
        var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        var out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8);
        out.print("220 ready\r\n");
        out.flush();
        for (String line; (line = in.readLine()) != null; ) {
            String reply = "250 ok";
            if (line.startsWith("EHLO")) {
                reply = "250-hello\r\n250 AUTH PLAIN";
            } else if (line.startsWith("AUTH PLAIN")) {
                String login = new String(Base64.getDecoder().decode(line.substring(11)), StandardCharsets.UTF_8);
                reply = login.endsWith("\0store@gmail.com\0" + RIGHT) ? "235 welcome" : "535 not accepted";
            } else if (line.equals("DATA")) {
                out.print("354 go\r\n");
                out.flush();
                var text = new StringBuilder();
                while (!(line = in.readLine()).equals(".")) {
                    text.append(line).append('\n');
                }
                RECEIVED.add(text.toString());
            } else if (line.equals("QUIT")) {
                reply = "221 bye";
            }
            out.print(reply + "\r\n");
            out.flush();
        }
    }
}
