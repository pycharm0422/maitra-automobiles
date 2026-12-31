package in.maitraautomobiles.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
    /** A newcomer has never logged in before now. */
    record Me(String email, String phone, String name, boolean admin, boolean hasPassword, boolean newcomer) {}

    record NameInput(@NotBlank(message = "Enter your name.") @Size(max = 120, message = "The name is too long.") String name) {}

    private final ContactReader contacts;
    private final LoginCodeService codes;
    private final AccountService accounts;
    private final UserRepository users;
    private final SessionOpener sessions;

    AccountController(ContactReader contacts, LoginCodeService codes, AccountService accounts, UserRepository users,
                      SessionOpener sessions) {
        this.contacts = contacts;
        this.codes = codes;
        this.accounts = accounts;
        this.users = users;
        this.sessions = sessions;
    }

    /** Answers "no content" for a visitor who is not logged in. Calls UserRepository.get and view. */
    @GetMapping("/me")
    ResponseEntity<Me> me(@AuthenticationPrincipal AppUser user) {
        if (user == null) {
            return ResponseEntity.noContent().build();
        }
        // Read again, because an admin change can alter this account after it logged in.
        return ResponseEntity.ok(view(users.get(user.id())));
    }

    /** Saves a new name for the logged-in person. Calls AccountService.rename and reopen. */
    @PutMapping("/account/name")
    Me rename(@Valid @RequestBody NameInput in, @AuthenticationPrincipal AppUser user, HttpServletRequest request,
              HttpServletResponse response) {
        return reopen(accounts.rename(user.id(), in.name()), request, response);
    }

    /**
     * Adds or replaces the email or mobile number, once a code has shown that it belongs to this person. Calls
     * ContactReader.read, LoginCodeService.verify, AccountService.addContact and reopen.
     */
    @PutMapping("/account/contact")
    Me addContact(@Valid @RequestBody ContactCode in, @AuthenticationPrincipal AppUser user, HttpServletRequest request,
                  HttpServletResponse response) {
        Contact contact = contacts.read(in.contact());
        codes.verify(contact, in.code());
        return reopen(accounts.addContact(user.id(), contact), request, response);
    }

    /** The session holds a copy of the account, so a change needs a fresh one. Calls SessionOpener.open and view. */
    private Me reopen(AppUser changed, HttpServletRequest request, HttpServletResponse response) {
        sessions.open(changed, request, response);
        return view(changed);
    }

    /**
     * Turns an account into what the page may see. Calls UserRepository.hasPassword and UserRepository.isFirstLogin.
     */
    private Me view(AppUser user) {
        return new Me(user.email(), user.phone(), user.name() == null ? "" : user.name(), user.admin(),
                users.hasPassword(user.id()), users.isFirstLogin(user.id()));
    }
}
