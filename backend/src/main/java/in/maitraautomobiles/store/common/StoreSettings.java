package in.maitraautomobiles.store.common;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** What an admin has changed in the dashboard. A setting that nobody has changed is empty, and its owner knows the default. */
@Repository
public class StoreSettings {
    private final JdbcClient db;

    StoreSettings(JdbcClient db) {
        this.db = db;
    }

    /** Reads a setting. Empty when no admin has changed it. */
    public Optional<String> find(String name) {
        return db.sql("select value from store_settings where name = ?").param(name).query(String.class).optional();
    }

    /** Stores a setting in place of the earlier one. */
    public void save(String name, String value) {
        db.sql("""
                insert into store_settings (name, value) values (?, ?)
                on conflict (name) do update set value = excluded.value""").params(name, value).update();
    }

    /** Deletes a setting, so its default counts again. */
    public void remove(String name) {
        db.sql("delete from store_settings where name = ?").param(name).update();
    }
}
