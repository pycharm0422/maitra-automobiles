package in.maitraautomobiles.store.auth;

import java.sql.Types;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class UserRepository {
    private static final String COLUMNS = "id, email, phone, name, role";

    private final JdbcClient db;

    UserRepository(JdbcClient db) {
        this.db = db;
    }

    /** Reads one account by its id. */
    AppUser get(long id) {
        return db.sql("select " + COLUMNS + " from users where id = ?").param(id).query(AppUser.class).single();
    }

    /** Reads the account with this number. Empty when there is none. */
    Optional<AppUser> findByPhone(String phone) {
        return db.sql("select " + COLUMNS + " from users where phone = ?").param(phone).query(AppUser.class).optional();
    }

    /** The account with this number, or else the one with this email. */
    Optional<Long> findId(String phone, String email) {
        return db.sql("select id from users where phone = :phone or email = :email order by (phone = :phone) desc nulls last limit 1")
                .param("phone", phone).param("email", email, Types.VARCHAR).query(Long.class).optional();
    }

    /** Opens an account for someone who has not logged in yet. */
    void addIfNew(String name, String phone, String email) {
        db.sql("insert into users (name, phone, email, last_login_at) values (?, ?, ?, null) on conflict do nothing")
                .param(1, name).param(2, phone).param(3, email, Types.VARCHAR).update();
    }

    /** Says whether the account is an admin right now. */
    boolean isAdmin(long id) {
        return db.sql("select exists (select 1 from users where id = ? and role = 'ADMIN')").param(id).query(Boolean.class).single();
    }

    /** Adds the person, or finds the account that already has this email or number. Calls column. */
    AppUser save(Contact contact, String name) {
        String column = column(contact);
        return db.sql("""
                insert into users (%1$s, name) values (:contact, :name)
                on conflict (%1$s) do update set last_login_at = now(), name = coalesce(users.name, excluded.name)
                returning %2$s""".formatted(column, COLUMNS))
                .param("contact", contact.value()).param("name", name, Types.VARCHAR).query(AppUser.class).single();
    }

    /** Both times are the same until the second login. */
    boolean isFirstLogin(long id) {
        return db.sql("select last_login_at = created_at from users where id = ?").param(id).query(Boolean.class).single();
    }

    /** Stores the role, ADMIN or CUSTOMER. */
    void setRole(long id, String role) {
        db.sql("update users set role = ? where id = ?").params(role, id).update();
    }

    /** Stores the name. */
    void setName(long id, String name) {
        db.sql("update users set name = ? where id = ?").params(name, id).update();
    }

    /** Returns false when another account already has this email or number. Calls column. */
    boolean setContact(long id, Contact contact) {
        try {
            db.sql("update users set " + column(contact) + " = ? where id = ?").params(contact.value(), id).update();
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    /** Stores the hash of a password. */
    void setPasswordHash(long id, String hash) {
        db.sql("update users set password_hash = ? where id = ?").params(hash, id).update();
    }

    /** Reads the hash of the account's password. Empty when there is no account or no password. Calls column. */
    Optional<String> passwordHash(Contact contact) {
        return db.sql("select password_hash from users where password_hash is not null and " + column(contact) + " = ?")
                .param(contact.value()).query(String.class).optional();
    }

    /** Says whether the account has a password. */
    boolean hasPassword(long id) {
        return db.sql("select password_hash is not null from users where id = ?").param(id).query(Boolean.class).single();
    }

    /** Gives the database column for this kind of contact. */
    private static String column(Contact contact) {
        return switch (contact.kind()) {
            case EMAIL -> "email";
            case MOBILE -> "phone";
        };
    }
}
