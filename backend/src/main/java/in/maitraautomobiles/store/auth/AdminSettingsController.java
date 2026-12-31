package in.maitraautomobiles.store.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Settings that an admin changes in the dashboard. */
@RestController
@RequestMapping("/api/admin/settings")
class AdminSettingsController {
    record Settings(String adminPhone, LoginWays.Choice loginWays) {}

    record WaysInput(@NotNull(message = "Choose how people log in.") LoginWays.Choice loginWays) {}

    private final AdminPhone adminPhone;
    private final ContactReader contacts;
    private final LoginCodeService codes;
    private final AccountService accounts;
    private final LoginWays ways;
    private final UserRepository users;

    AdminSettingsController(AdminPhone adminPhone, ContactReader contacts, LoginCodeService codes, AccountService accounts,
                            LoginWays ways, UserRepository users) {
        this.adminPhone = adminPhone;
        this.contacts = contacts;
        this.codes = codes;
        this.accounts = accounts;
        this.ways = ways;
        this.users = users;
    }

    /** Gives the admin number and the login choice to the Settings page. Calls LoginWays.choice. */
    @GetMapping
    Settings settings() {
        return new Settings(adminPhone.current(), ways.choice());
    }

    /**
     * The code goes to the new number, so a typing mistake cannot hand the dashboard to a stranger. Calls
     * ContactReader.read, AccountService.requireMobile, LoginCodeService.verify, AccountService.changeAdminPhone and
     * settings.
     */
    @PutMapping("/admin-phone")
    Settings changeAdminPhone(@Valid @RequestBody ContactCode in) {
        Contact contact = contacts.read(in.contact());
        AccountService.requireMobile(contact);
        codes.verify(contact, in.code());
        accounts.changeAdminPhone(contact);
        return settings();
    }

    /**
     * Saves whether people log in by email, mobile number or both. Calls UserRepository.get, LoginWays.change and
     * settings.
     */
    @PutMapping("/login-ways")
    Settings changeLoginWays(@Valid @RequestBody WaysInput in, @AuthenticationPrincipal AppUser admin) {
        ways.change(in.loginWays(), users.get(admin.id()));
        return settings();
    }
}
