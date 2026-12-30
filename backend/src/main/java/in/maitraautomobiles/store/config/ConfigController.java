package in.maitraautomobiles.store.config;

import in.maitraautomobiles.store.common.AppProperties;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class ConfigController {
    private final AppProperties props;

    ConfigController(AppProperties props) {
        this.props = props;
    }

    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /** The settings that the pages may know. Never add a secret here. */
    @GetMapping("/config")
    Map<String, Object> config() {
        return Map.of("business", props.business(), "googleLogin", props.google().enabled(),
                "demoPayments", props.payments().demo(), "mobileCodes", props.sms().enabled());
    }
}
