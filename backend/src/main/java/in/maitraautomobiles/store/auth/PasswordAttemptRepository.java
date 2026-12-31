package in.maitraautomobiles.store.auth;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Recent wrong passwords, which slow down guessing. */
@Repository
class PasswordAttemptRepository {
    private static final String RECENT = " and created_at > now() - interval '15 minutes'";

    private final JdbcClient db;

    PasswordAttemptRepository(JdbcClient db) {
        this.db = db;
    }

    /** Records a try and deletes the ones of earlier days. Returns its id. */
    long add(Contact contact, String ip) {
        db.sql("delete from password_attempts where created_at < now() - interval '1 day'").update();
        return db.sql("insert into password_attempts (contact, ip) values (?, ?) returning id")
                .params(contact.value(), ip).query(Long.class).single();
    }

    /** Counts the tries for one account in the last 15 minutes. */
    long recentFor(Contact contact) {
        return db.sql("select count(*) from password_attempts where contact = ?" + RECENT)
                .param(contact.value()).query(Long.class).single();
    }

    /** Counts the tries from one internet address in the last 15 minutes. */
    long recentFrom(String ip) {
        return db.sql("select count(*) from password_attempts where ip = ?" + RECENT).param(ip).query(Long.class).single();
    }

    /** Deletes one try, for one that was refused before the password was checked. */
    void remove(long id) {
        db.sql("delete from password_attempts where id = ?").param(id).update();
    }

    /** Forgets the tries for an account after a right password. */
    void clear(Contact contact) {
        db.sql("delete from password_attempts where contact = ?").param(contact.value()).update();
    }
}
