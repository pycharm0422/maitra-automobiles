package in.maitraautomobiles.store.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import in.maitraautomobiles.store.Samples;
import in.maitraautomobiles.store.auth.LoginWays;
import in.maitraautomobiles.store.social.SocialLinks;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** ConfigController and PagesController. */
class ConfigTest {
    @Test
    void thePagesGetTheSettingsButNeverASecret() {
        var ways = mock(LoginWays.class);
        when(ways.email()).thenReturn(false);
        when(ways.mobile()).thenReturn(true);
        var s = new Samples.Settings();
        s.googleId = "google-secret";
        var controller = new ConfigController(s.build(), ways, mock(SocialLinks.class), new MockEnvironment());
        var config = controller.config();
        assertThat(config).containsEntry("googleLogin", false).containsEntry("mobileCodes", true)
                .containsEntry("loginWays", Map.of("email", false, "mobile", true));
        assertThat(config.toString()).doesNotContain(Samples.SECRET, "google-secret", "key-secret", "hook-secret", "boss@example.com");
        assertThat(controller.health()).containsEntry("status", "ok");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/scooters", "/bikes", "/vehicles/22", "/login", "/login/done", "/register", "/reset", "/account", "/cart", "/checkout",
            "/bookings", "/bookings/MA26-1001", "/pay/token", "/pay-link/token", "/pages/contact", "/admin", "/admin/requests"})
    void everyAddressOfTheWebsiteOpensThePage(String address) throws Exception {
        MockMvcBuilders.standaloneSetup(new PagesController()).build().perform(get(address))
                .andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }
}
