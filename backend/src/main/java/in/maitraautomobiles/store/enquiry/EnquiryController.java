package in.maitraautomobiles.store.enquiry;

import in.maitraautomobiles.store.auth.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class EnquiryController {
    private final EnquiryService enquiries;

    EnquiryController(EnquiryService enquiries) {
        this.enquiries = enquiries;
    }

    /** Open to visitors who are not logged in. Calls idOf and EnquiryService.send. */
    @PostMapping("/api/enquiries")
    void send(@Valid @RequestBody EnquiryInput in, @AuthenticationPrincipal AppUser user, HttpServletRequest request) {
        enquiries.send(in, idOf(user), request.getRemoteAddr());
    }

    /** The short "I am interested" form that opens after login. Calls idOf and EnquiryService.interested. */
    @PostMapping("/api/enquiries/interest")
    void interested(@Valid @RequestBody InterestInput in, @AuthenticationPrincipal AppUser user, HttpServletRequest request) {
        enquiries.interested(in, idOf(user), request.getRemoteAddr());
    }

    /** Gives the id of the logged-in person, or null for a visitor. */
    private static Long idOf(AppUser user) {
        return user == null ? null : user.id();
    }
}
