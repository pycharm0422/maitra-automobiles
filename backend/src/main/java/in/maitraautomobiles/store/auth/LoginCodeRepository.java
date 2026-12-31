package in.maitraautomobiles.store.auth;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class LoginCodeRepository {
    record StoredCode(long id, String codeHash) {}

    private final JdbcClient db;

    LoginCodeRepository(JdbcClient db) {
        this.db = db;
    }

    /** Counts the codes made for a contact in the last seconds. */
    long sentTo(String contact, int withinSeconds) {
        return db.sql("select count(*) from login_codes where contact = ? and created_at > now() - make_interval(secs => ?)")
                .params(contact, withinSeconds).query(Long.class).single();
    }

    /** Counts the codes asked for from one internet address in the last seconds. */
    long sentFromIp(String ip, int withinSeconds) {
        return db.sql("select count(*) from login_codes where ip = ? and created_at > now() - make_interval(secs => ?)")
                .params(ip, withinSeconds).query(Long.class).single();
    }

    /** Stores the hash of a new code, which works for 10 minutes. Returns its id. */
    long add(String contact, String codeHash, String ip) {
        return db.sql("""
                insert into login_codes (contact, code_hash, ip, expires_at)
                values (?, ?, ?, now() + interval '10 minutes') returning id""")
                .params(contact, codeHash, ip).query(Long.class).single();
    }

    /** Counts a try and reads the newest code in one statement, which stops parallel guessing. */
    Optional<StoredCode> tryNewest(String contact, int maxAttempts) {
        return db.sql("""
                update login_codes set attempts = attempts + 1
                where id = (select id from login_codes where contact = ? order by id desc limit 1)
                  and used_at is null and expires_at > now() and attempts < ?
                returning id, code_hash""")
                .params(contact, maxAttempts).query(StoredCode.class).optional();
    }

    /** Returns false when the code had already been used. */
    boolean markUsed(long id) {
        return db.sql("update login_codes set used_at = now() where id = ? and used_at is null").param(id).update() == 1;
    }

    /** Deletes a code that could not be sent. */
    void delete(long id) {
        db.sql("delete from login_codes where id = ?").param(id).update();
    }

    /** Deletes the codes of earlier days. */
    void deleteOld() {
        db.sql("delete from login_codes where created_at < now() - interval '1 day'").update();
    }
}
