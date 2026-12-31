package in.maitraautomobiles.store.config;

import in.maitraautomobiles.store.auth.LoginWays;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.social.SocialLinks;
import java.util.Map;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ConfigController {
    private final AppProperties props;
    private final LoginWays ways;
    private final SocialLinks links;
    private final boolean testStore;

    ConfigController(AppProperties props, LoginWays ways, SocialLinks links, Environment environment) {
        this.props = props;
        this.ways = ways;
        this.links = links;
        this.testStore = environment.matchesProfiles("dev | test | qa");
    }

    /** Answers that the server is running. The hosting service asks this. */
    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /**
     * The settings that the pages may know. Never add a secret here. Calls LoginWays.email, LoginWays.mobile and
     * SocialLinks.all.
     */
    @GetMapping("/config")
    Map<String, Object> config() {
        return Map.of("business", props.business(), "googleLogin", props.google().enabled() && ways.email(),
                "testStore", testStore, "mobileCodes", props.sms().enabled(),
                "loginWays", Map.of("email", ways.email(), "mobile", ways.mobile()), "links", links.all());
    }
}
