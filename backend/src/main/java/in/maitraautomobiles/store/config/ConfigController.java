package in.maitraautomobiles.store.config;

import in.maitraautomobiles.store.common.AppProperties;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ConfigController {
    private final AppProperties props;
    private final boolean testStore;

    ConfigController(AppProperties props, Environment environment) {
        this.props = props;
        this.testStore = environment.matchesProfiles("dev | test | qa");
    }

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /** The settings that the pages may know. Never add a secret here. */
    @GetMapping("/config")
    Map<String, Object> config() {
        return Map.of("business", props.business(), "googleLogin", props.google().enabled(),
                "testStore", testStore, "mobileCodes", props.sms().enabled());
    }
}
