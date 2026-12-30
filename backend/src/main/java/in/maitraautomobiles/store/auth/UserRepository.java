package in.maitraautomobiles.store.auth;

import java.sql.Types;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class UserRepository {
    private final JdbcClient db;

    UserRepository(JdbcClient db) {
        this.db = db;
    }

    /** Adds the person, or updates the account that already has this email. */
    AppUser save(String email, String name, String role) {
        return db.sql("""
                insert into users (email, name, role) values (:email, :name, :role)
                on conflict (email) do update
                  set last_login_at = now(), role = excluded.role, name = coalesce(users.name, excluded.name)
                returning id, email, name, role""")
                .param("email", email).param("name", name, Types.VARCHAR).param("role", role)
                .query(AppUser.class).single();
    }
}
