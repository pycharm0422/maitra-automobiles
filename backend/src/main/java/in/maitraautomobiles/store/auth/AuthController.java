package in.maitraautomobiles.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Logging in, which also opens an account for someone new. "contact" is an email or a mobile number. */
@RestController
@RequestMapping("/api/auth")
class AuthController {
    static final String NO_CONTACT = "Enter your email or mobile number.";
    static final String NO_CODE = "Enter the 6-digit code.";

    record ContactInput(@NotBlank(message = NO_CONTACT) String contact) {}

    /** The code is filled only in development. */
    record CodeSent(String testCode) {}

    /** The name is for a new account. A password sets a new one, or replaces the old one. */
    record CodeInput(@NotBlank(message = NO_CONTACT) String contact,
                     @NotNull(message = NO_CODE) @Pattern(regexp = "\\d{6}", message = NO_CODE) String code,
                     @Size(max = 120, message = "The name is too long.") String name,
                     String password) {}

    record PasswordInput(@NotBlank(message = NO_CONTACT) String contact,
                         @NotBlank(message = "Enter your password.")
                         @Size(max = 200, message = "The password is too long.") String password) {}

    private final ContactReader contacts;
    private final LoginCodeService codes;
    private final PasswordService passwords;
    private final AccountService accounts;
    private final SessionOpener sessions;
    private final LoginWays ways;

    AuthController(ContactReader contacts, LoginCodeService codes, PasswordService passwords, AccountService accounts,
                   SessionOpener sessions, LoginWays ways) {
        this.contacts = contacts;
        this.codes = codes;
        this.passwords = passwords;
        this.accounts = accounts;
        this.sessions = sessions;
        this.ways = ways;
    }

    /**
     * Someone who is logged in can also get a code for a contact that is not for logging in, to add it to the
     * account. Calls ContactReader.read, LoginWays.check and LoginCodeService.send.
     */
    @PostMapping("/code")
    CodeSent sendCode(@Valid @RequestBody ContactInput in, @AuthenticationPrincipal AppUser user, HttpServletRequest request) {
        Contact contact = contacts.read(in.contact());
        if (user == null) {
            ways.check(contact);
        }
        return new CodeSent(codes.send(contact, request.getRemoteAddr()));
    }

    /**
     * A right code proves who the visitor is, so it can open an account, log in, or replace a forgotten password.
     * Someone who is logged in and chooses a password keeps their account, and the proven contact is added to it.
     * Calls ContactReader.read, LoginWays.check, PasswordService.checkUsable, LoginCodeService.verify,
     * AccountService.addContact or AccountService.signIn, PasswordService.set and SessionOpener.open.
     */
    @PostMapping("/verify")
    void verify(@Valid @RequestBody CodeInput in, @AuthenticationPrincipal AppUser loggedIn, HttpServletRequest request,
                HttpServletResponse response) {
        Contact contact = contacts.read(in.contact());
        ways.check(contact);
        if (in.password() != null) {
            passwords.checkUsable(in.password());
        }
        codes.verify(contact, in.code());
        AppUser user = loggedIn != null && in.password() != null
                ? accounts.addContact(loggedIn.id(), contact) : accounts.signIn(contact, in.name());
        if (in.password() != null) {
            passwords.set(user.id(), in.password());
        }
        sessions.open(user, request, response);
    }

    /**
     * Logs in with a password instead of a code. Calls ContactReader.read, LoginWays.check, PasswordService.verify,
     * AccountService.signIn and SessionOpener.open.
     */
    @PostMapping("/password")
    void password(@Valid @RequestBody PasswordInput in, HttpServletRequest request, HttpServletResponse response) {
        Contact contact = contacts.read(in.contact());
        ways.check(contact);
        passwords.verify(contact, in.password(), request.getRemoteAddr());
        sessions.open(accounts.signIn(contact, null), request, response);
    }
}
