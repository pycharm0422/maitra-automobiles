package in.maitraautomobiles.store.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** React draws these pages in the browser, so each address serves the same file. */
@Controller
class PagesController {
    /** Gives React's page for every address of the website. */
    @GetMapping({"/", "/vehicles/{id}", "/scooters", "/bikes", "/login", "/login/done", "/register", "/reset", "/account", "/cart", "/checkout",
            "/bookings", "/bookings/{number}", "/pages/{page}", "/pay/{token}", "/pay-link/{token}", "/admin", "/admin/{section}"})
    String app() {
        return "forward:/index.html";
    }
}
