package in.maitraautomobiles.store.auth;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.common.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** Reads the real settings files of each profile. The repository is public, so the fixed code must never leave dev. */
class LoginCodeProfilesTest {
    @Configuration
    @EnableConfigurationProperties(AppProperties.class)
    @Import(LoginCodeConfig.class)
    static class Settings {}

    private final ApplicationContextRunner app = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(Settings.class);

    @Test
    void devAlwaysUsesTheSameCode() {
        app.withPropertyValues("spring.profiles.active=dev").run(c -> {
            assertThat(c.getBean(CodeGenerator.class).next()).isEqualTo("123456");
            assertThat(c.getBean(CodeGenerator.class).fixed()).isTrue();
        });
    }

    @Test
    void testQaProdAndNoProfileUseRandomCodesEvenWhenAFixedOneIsSet() {
        for (String profile : new String[] {"test", "qa", "prod", "", "dev,prod", "dev,qa"}) {
            app.withPropertyValues("spring.profiles.active=" + profile, "app.login.fixed-code=123456",
                    "app.secret=0123456789012345678901234567890123456789").run(c -> {
                CodeGenerator codes = c.getBean(CodeGenerator.class);
                assertThat(codes.fixed()).as(profile).isFalse();
                assertThat(java.util.stream.Stream.generate(codes::next).limit(20).distinct().count()).isGreaterThan(10);
            });
        }
    }

    @Test
    void qaHasSamplesAndPretendPaymentsAndNeedsItsOwnSecret() {
        app.withPropertyValues("spring.profiles.active=qa").run(c -> assertThat(c).hasFailed());
        app.withPropertyValues("spring.profiles.active=qa", "app.secret=0123456789012345678901234567890123456789").run(c -> {
            AppProperties p = c.getBean(AppProperties.class);
            assertThat(p.payments().demo()).isTrue();
            assertThat(p.mail().mode()).isEqualTo("log");
            assertThat(p.seedSamples()).isTrue();
        });
    }

    @Test
    void aRazorpayKeyReplacesThePretendPaymentsInEveryTestProfile() {
        for (String profile : new String[] {"dev", "test", "qa"}) {
            app.withPropertyValues("spring.profiles.active=" + profile, "app.secret=0123456789012345678901234567890123456789",
                    "app.payments.key-id= rzp_test_x ", "app.payments.key-secret=s").run(c -> {
                AppProperties.Payments p = c.getBean(AppProperties.class).payments();
                assertThat(p.mode()).as(profile).isEqualTo("razorpay");
                assertThat(p.keyId()).isEqualTo("rzp_test_x");
            });
        }
    }

    @Test
    void prodTurnsOffEveryTestFeatureAndNeedsASecret() {
        app.withPropertyValues("spring.profiles.active=prod").run(c -> assertThat(c).hasFailed());
        app.withPropertyValues("spring.profiles.active=prod", "app.secret=0123456789012345678901234567890123456789").run(c -> {
            AppProperties p = c.getBean(AppProperties.class);
            assertThat(p.payments().demo()).isFalse();
            assertThat(p.mail().mode()).isEqualTo("resend");
            assertThat(p.sms().enabled()).isFalse();
            assertThat(p.seedSamples()).isFalse();
            assertThat(p.adminEmails()).isEmpty();
            assertThat(p.adminPhone()).isEmpty();
        });
    }
}
