package in.maitraautomobiles.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** What a logged-in person can see and change about their own account. */
@RestController
@RequestMapping("/api")
class AccountController {
    record Me(String email, String phone, String name, boolean admin, boolean hasPassword) {}

    record NameInput(@NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name) {}

    record ContactCode(@NotBlank(message = AuthController.NO_CONTACT) String contact,
                       @NotNull(message = AuthController.NO_CODE)
                       @Pattern(regexp = "\\d{6}", message = AuthController.NO_CODE) String code) {}

    private final LoginCodeService codes;
    private final AccountService accounts;
    private final UserRepository users;
    private final SessionOpener sessions;

    AccountController(LoginCodeService codes, AccountService accounts, UserRepository users, SessionOpener sessions) {
        this.codes = codes;
        this.accounts = accounts;
        this.users = users;
        this.sessions = sessions;
    }

    /** Answers "no content" for a visitor who is not logged in. */
    @GetMapping("/me")
    ResponseEntity<Me> me(@AuthenticationPrincipal AppUser user) {
        if (user == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(view(user));
    }

    @PutMapping("/account/name")
    Me rename(@Valid @RequestBody NameInput in, @AuthenticationPrincipal AppUser user, HttpServletRequest request,
              HttpServletResponse response) {
        return reopen(accounts.rename(user.id(), in.name()), request, response);
    }

    /** Adds or replaces the email or mobile number, once a code has shown that it belongs to this person. */
    @PutMapping("/account/contact")
    Me addContact(@Valid @RequestBody ContactCode in, @AuthenticationPrincipal AppUser user, HttpServletRequest request,
                  HttpServletResponse response) {
        Contact contact = Contact.parse(in.contact());
        codes.verify(contact, in.code());
        return reopen(accounts.addContact(user.id(), contact), request, response);
    }

    /** The session holds a copy of the account, so a change needs a fresh one. */
    private Me reopen(AppUser changed, HttpServletRequest request, HttpServletResponse response) {
        sessions.open(changed, request, response);
        return view(changed);
    }

    private Me view(AppUser user) {
        return new Me(user.email(), user.phone(), user.name() == null ? "" : user.name(), user.admin(),
                users.hasPassword(user.id()));
    }
}
