package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.StoreSettings;
import org.springframework.stereotype.Component;

/** The mobile number whose account is an admin. It starts from the settings, until an admin changes it in the dashboard. */
@Component
class AdminPhone {
    private static final String SETTING = "admin-phone";

    private final StoreSettings settings;
    private final String starting;
    private final String alias;

    AdminPhone(StoreSettings settings, AppProperties props) {
        this.settings = settings;
        this.starting = props.adminPhone();
        this.alias = props.adminPhoneAlias();
    }

    /** Empty when no number has been set. Calls StoreSettings.find. */
    String current() {
        return settings.find(SETTING).orElse(starting);
    }

    /** The made-up number has an alias, so that miscounting its digits does not matter. */
    String withoutAlias(String number) {
        return !alias.isEmpty() && number.equals(alias) ? starting : number;
    }

    /**
     * The settings can hold a made-up number, which must be able to log in although no real phone has it. Calls
     * current.
     */
    boolean allows(String number) {
        return !number.isEmpty() && (number.equals(starting) || number.equals(current()));
    }

    /** Stores the new admin number. Calls StoreSettings.save. */
    void change(String number) {
        settings.save(SETTING, number);
    }
}
