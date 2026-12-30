package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.AppProperties;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The mobile number whose account is an admin. It starts from the settings, until an admin changes it in the dashboard. */
@Repository
class AdminPhone {
    private final JdbcClient db;
    private final String starting;
    private final String alias;

    AdminPhone(JdbcClient db, AppProperties props) {
        this.db = db;
        this.starting = props.adminPhone();
        this.alias = props.adminPhoneAlias();
    }

    /** Empty when no number has been set. */
    String current() {
        return db.sql("select value from store_settings where name = 'admin-phone'").query(String.class).optional().orElse(starting);
    }

    /** The made-up number has an alias, so that miscounting its digits does not matter. */
    String withoutAlias(String number) {
        return !alias.isEmpty() && number.equals(alias) ? starting : number;
    }

    /** The settings can hold a made-up number, which must be able to log in although no real phone has it. */
    boolean allows(String number) {
        return !number.isEmpty() && (number.equals(starting) || number.equals(current()));
    }

    void change(String number) {
        db.sql("""
                insert into store_settings (name, value) values ('admin-phone', ?)
                on conflict (name) do update set value = excluded.value""").param(number).update();
    }
}
