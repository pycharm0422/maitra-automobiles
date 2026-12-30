package in.maitraautomobiles.store.config;

import in.maitraautomobiles.store.common.AppProperties;
import java.util.Arrays;
import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Stops the server when a test store could mix with the live one: two profiles at once, or live payment keys. */
@Component
class ProfileCheck {
    private static final List<String> PROFILES = List.of("dev", "test", "qa", "prod");

    ProfileCheck(Environment environment, AppProperties props) {
        List<String> on = Arrays.stream(environment.getActiveProfiles()).filter(PROFILES::contains).toList();
        if (on.size() > 1) {
            throw new IllegalStateException("Choose only one of the profiles dev, test, qa and prod, not " + on);
        }
        if (!on.isEmpty() && !on.contains("prod") && props.payments().keyId().startsWith("rzp_live")) {
            throw new IllegalStateException("Live Razorpay keys take real money, so only the prod profile may use them");
        }
    }
}
