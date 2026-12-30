package in.maitraautomobiles.store.auth;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Settings that an admin changes in the dashboard. */
@RestController
@RequestMapping("/api/admin/settings")
class AdminSettingsController {
    record Settings(String adminPhone) {}

    private final AdminPhone adminPhone;
    private final ContactReader contacts;
    private final LoginCodeService codes;
    private final AccountService accounts;

    AdminSettingsController(AdminPhone adminPhone, ContactReader contacts, LoginCodeService codes, AccountService accounts) {
        this.adminPhone = adminPhone;
        this.contacts = contacts;
        this.codes = codes;
        this.accounts = accounts;
    }

    @GetMapping
    Settings settings() {
        return new Settings(adminPhone.current());
    }

    /** The code goes to the new number, so a typing mistake cannot hand the dashboard to a stranger. */
    @PutMapping("/admin-phone")
    Settings changeAdminPhone(@Valid @RequestBody ContactCode in) {
        Contact contact = contacts.read(in.contact());
        AccountService.requireMobile(contact);
        codes.verify(contact, in.code());
        accounts.changeAdminPhone(contact);
        return settings();
    }
}
