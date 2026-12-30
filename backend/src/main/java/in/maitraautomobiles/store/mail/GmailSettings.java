package in.maitraautomobiles.store.mail;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.SecretBox;
import in.maitraautomobiles.store.common.StoreSettings;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The Gmail account that the store sends from. An admin's choice in the dashboard comes before the server's settings. */
@Component
class GmailSettings {
    private static final Logger log = LoggerFactory.getLogger(GmailSettings.class);
    private static final String ADDRESS = "gmail-address";
    private static final String PASSWORD = "gmail-app-password";

    private final StoreSettings settings;
    private final SecretBox box;
    private final GmailAccount fromServer;

    GmailSettings(StoreSettings settings, SecretBox box, AppProperties props) {
        this.settings = settings;
        this.box = box;
        this.fromServer = new GmailAccount(props.mail().gmailAddress(), props.mail().gmailAppPassword());
    }

    /** Empty when nobody has set up Gmail. */
    Optional<GmailAccount> current() {
        return fromDashboard().or(() -> Optional.of(fromServer).filter(GmailAccount::complete));
    }

    Optional<GmailAccount> fromDashboard() {
        var address = settings.find(ADDRESS);
        var locked = settings.find(PASSWORD);
        if (address.isEmpty() || locked.isEmpty()) {
            return Optional.empty();
        }
        var password = box.open(locked.get());
        if (password.isEmpty()) {
            log.error("The stored Gmail app password cannot be read, because APP_SECRET has changed. Enter it again in Admin, under Settings.");
        }
        return password.map(p -> new GmailAccount(address.get(), p));
    }

    @Transactional
    void save(GmailAccount account) {
        settings.save(ADDRESS, account.address());
        settings.save(PASSWORD, box.lock(account.appPassword()));
    }

    @Transactional
    void remove() {
        settings.remove(ADDRESS);
        settings.remove(PASSWORD);
    }
}
