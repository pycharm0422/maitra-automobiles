package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.auth.AppUser;
import in.maitraautomobiles.store.auth.LinkLogin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Opens the links that were sent by email or WhatsApp. The code in the link replaces the login form. */
@RestController
@RequestMapping("/api/pay-link/{token}")
class PayLinkController {
    private static final String BAD_LINK = "This link is not complete. Open the whole link from the message.";

    record LinkInput(@NotNull(message = BAD_LINK) @Pattern(regexp = "\\d{6}", message = BAD_LINK) String otp,
                     @NotNull(message = BAD_LINK) Channel via) {}

    record LinkView(String number, String customerName) {}

    private final PaymentRequests requests;
    private final LinkLogin login;

    PayLinkController(PaymentRequests requests, LinkLogin login) {
        this.requests = requests;
        this.login = login;
    }

    /** Says which booking the link is for, so that the page can tell whether the visitor owns it. Calls PaymentRequests.byLoginToken. */
    @GetMapping
    LinkView view(@PathVariable String token) {
        Booking b = requests.byLoginToken(token);
        return new LinkView(b.number(), b.customerName());
    }

    /**
     * Signs the customer in, and registers them first when they are new. Calls LinkLogin.signIn to check the code and find
     * the account, PaymentRequests.giveTo to put the booking in that account, and LinkLogin.open to start the session.
     */
    @PostMapping("/login")
    LinkView login(@PathVariable String token, @Valid @RequestBody LinkInput in, HttpServletRequest request, HttpServletResponse response) {
        Booking b = requests.byLoginToken(token);
        requests.checkNotCancelled(b);
        AppUser user = login.signIn(in.via().contact(b), in.otp(), b.customerName(), b.phone(), b.email());
        requests.giveTo(b, user.id());
        login.open(user, request, response);
        return new LinkView(b.number(), b.customerName());
    }
}
