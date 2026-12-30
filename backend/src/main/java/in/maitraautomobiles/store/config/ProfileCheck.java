package in.maitraautomobiles.store.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Stops the server when two of the three profiles are on, so dev shortcuts can never mix with the live store. */
@Component
class ProfileCheck {
    private static final List<String> PROFILES = List.of("dev", "test", "prod");

    ProfileCheck(Environment environment) {
        List<String> on = Arrays.stream(environment.getActiveProfiles()).filter(PROFILES::contains).toList();
        if (on.size() > 1) {
            throw new IllegalStateException("Choose only one of the profiles dev, test and prod, not " + on);
        }
    }
}
