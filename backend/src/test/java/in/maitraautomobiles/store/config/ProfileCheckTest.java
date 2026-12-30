package in.maitraautomobiles.store.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import in.maitraautomobiles.store.auth.LoginWays;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.social.SocialLinks;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class ProfileCheckTest {
    @Configuration
    @EnableConfigurationProperties(AppProperties.class)
    @Import({ProfileCheck.class, ConfigController.class})
    static class Settings {}

    private boolean starts(String profile, String key) {
        boolean[] started = new boolean[1];
        run(profile, key).run(c -> started[0] = c.getStartupFailure() == null);
        return started[0];
    }

    private ApplicationContextRunner run(String profile, String key) {
        return new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(Settings.class)
                .withBean(LoginWays.class, () -> mock(LoginWays.class)).withBean(SocialLinks.class, () -> mock(SocialLinks.class))
                .withPropertyValues("spring.profiles.active=" + profile,
                        "app.secret=0123456789012345678901234567890123456789", "app.payments.key-id=" + key);
    }

    @Test
    void onlyOneProfileAtATime() {
        for (String one : new String[] {"dev", "test", "qa", "prod"}) {
            assertThat(starts(one, "")).as(one).isTrue();
        }
        assertThat(starts("dev,prod", "")).isFalse();
        assertThat(starts("qa,prod", "")).isFalse();
    }

    @Test
    void onlyProdTakesLivePaymentKeys() {
        assertThat(starts("prod", "rzp_live_x")).isTrue();
        assertThat(starts("qa", "rzp_live_x")).isFalse();
        assertThat(starts("dev", "rzp_live_x")).isFalse();
        assertThat(starts("qa", "rzp_test_x")).isTrue();
    }

    @Test
    void everyProfileExceptProdSaysThatItIsATestStore() {
        for (String test : new String[] {"dev", "test", "qa"}) {
            run(test, "").run(c -> assertThat(c.getBean(ConfigController.class).config()).containsEntry("testStore", true));
        }
        run("prod", "").run(c -> assertThat(c.getBean(ConfigController.class).config()).containsEntry("testStore", false));
    }
}
