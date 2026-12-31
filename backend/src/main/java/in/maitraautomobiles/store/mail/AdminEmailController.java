package in.maitraautomobiles.store.mail;

import in.maitraautomobiles.store.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Lets an admin choose the Gmail account that login codes and booking emails come from. */
@RestController
@RequestMapping("/api/admin/settings/email")
class AdminEmailController {
    /** The app password never leaves the server. "otherwise" is what sends email when there is no Gmail account. */
    record View(String address, boolean fromDashboard, String otherwise) {}

    /** An empty password keeps the one that is already stored for this address. */
    record Input(@NotBlank(message = "Enter the Gmail address.") @Email(message = "Enter a valid email.")
                 @Size(max = 254, message = "Enter a valid email.") String address,
                 @Size(max = 100, message = "The app password has 16 letters.") String appPassword) {}

    private static final Logger log = LoggerFactory.getLogger(AdminEmailController.class);

    private final GmailSettings settings;
    private final GmailSender gmail;
    private final ServerEmail server;

    AdminEmailController(GmailSettings settings, GmailSender gmail, ServerEmail server) {
        this.settings = settings;
        this.gmail = gmail;
        this.server = server;
    }

    /**
     * Shows which account sends the store's email. Calls GmailSettings.current, GmailSettings.fromDashboard and
     * ServerEmail.name.
     */
    @GetMapping
    View view() {
        return new View(settings.current().map(GmailAccount::address).orElse(""), settings.fromDashboard().isPresent(), server.name());
    }

    /**
     * Saves only an account that has just sent an email, because a wrong one would stop everyone from logging in.
     * Calls GmailSettings.current, GmailSender.send, GmailSettings.save and view.
     */
    @PutMapping
    View change(@Valid @RequestBody Input in) {
        var account = new GmailAccount(in.address(), in.appPassword() == null ? "" : in.appPassword());
        if (!account.complete()) {
            account = settings.current().filter(a -> a.address().equals(new GmailAccount(in.address(), "").address()))
                    .orElseThrow(() -> ApiException.badRequest("Enter the app password."));
        }
        try {
            gmail.send(account, account.address(), "Your store now sends email from this address",
                    "This is a test from Maitra Automobiles. Login codes and booking emails will come from this address.");
        } catch (MailAuthenticationException e) {
            log.warn("Gmail refused the app password for the address given in the dashboard");
            throw ApiException.badRequest("Gmail did not accept this address and app password, so nothing was changed. "
                    + "Use an app password, not the password you log in to Gmail with.");
        } catch (MailException e) {
            log.error("The test email through Gmail failed", e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Gmail could not send the test email, so nothing was changed. Please try again.");
        }
        settings.save(account);
        return view();
    }

    /** Goes back to the server's own settings. Calls GmailSettings.remove and view. */
    @DeleteMapping
    View remove() {
        settings.remove();
        return view();
    }
}
