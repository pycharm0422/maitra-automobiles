package in.maitraautomobiles.store.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
class AuthController {
    record EmailInput(@NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email.")
                      @Size(max = 254, message = "Enter a valid email.") String email) {}

    record CodeInput(@NotBlank(message = "Enter your email.") String email,
                     @NotNull(message = "Enter the 6-digit code.")
                     @Pattern(regexp = "\\d{6}", message = "Enter the 6-digit code.") String code) {}

    record Me(String email, String name, boolean admin) {}

    private final LoginCodeService codes;
    private final AccountService accounts;
    private final SessionOpener sessions;

    AuthController(LoginCodeService codes, AccountService accounts, SessionOpener sessions) {
        this.codes = codes;
        this.accounts = accounts;
        this.sessions = sessions;
    }

    /** Answers "no content" for a visitor who is not logged in. */
    @GetMapping("/me")
    ResponseEntity<Me> me(@AuthenticationPrincipal AppUser user) {
        if (user == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(new Me(user.email(), user.name() == null ? "" : user.name(), user.admin()));
    }

    @PostMapping("/auth/code")
    void sendCode(@Valid @RequestBody EmailInput in, HttpServletRequest request) {
        codes.send(in.email(), request.getRemoteAddr());
    }

    @PostMapping("/auth/verify")
    void verify(@Valid @RequestBody CodeInput in, HttpServletRequest request, HttpServletResponse response) {
        codes.verify(in.email(), in.code());
        sessions.open(accounts.signIn(in.email(), null), request, response);
    }
}
