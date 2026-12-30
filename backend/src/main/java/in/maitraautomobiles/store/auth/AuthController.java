package in.maitraautomobiles.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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

    AuthController(ContactReader contacts, LoginCodeService codes, PasswordService passwords, AccountService accounts,
                   SessionOpener sessions) {
        this.contacts = contacts;
        this.codes = codes;
        this.passwords = passwords;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    @PostMapping("/code")
    CodeSent sendCode(@Valid @RequestBody ContactInput in, HttpServletRequest request) {
        return new CodeSent(codes.send(contacts.read(in.contact()), request.getRemoteAddr()));
    }

    /** A right code proves who the visitor is, so it can open an account, log in, or replace a forgotten password. */
    @PostMapping("/verify")
    void verify(@Valid @RequestBody CodeInput in, HttpServletRequest request, HttpServletResponse response) {
        Contact contact = contacts.read(in.contact());
        if (in.password() != null) {
            passwords.checkUsable(in.password());
        }
        codes.verify(contact, in.code());
        AppUser user = accounts.signIn(contact, in.name());
        if (in.password() != null) {
            passwords.set(user.id(), in.password());
        }
        sessions.open(user, request, response);
    }

    @PostMapping("/password")
    void password(@Valid @RequestBody PasswordInput in, HttpServletRequest request, HttpServletResponse response) {
        Contact contact = contacts.read(in.contact());
        passwords.verify(contact, in.password(), request.getRemoteAddr());
        sessions.open(accounts.signIn(contact, null), request, response);
    }
}
