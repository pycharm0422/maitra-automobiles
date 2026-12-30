package in.maitraautomobiles.store;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.security.SecureRandom;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Service;

/** Emailed one-time codes, and the step shared with Google sign-in that opens the session. */
@Service
class LoginService {
    private static final int MAX_ATTEMPTS = 5;

    private final JdbcClient db;
    private final AppProperties props;
    private final MailService mail;
    private final SecureRandom random = new SecureRandom();
    private final HttpSessionSecurityContextRepository sessions = new HttpSessionSecurityContextRepository();

    LoginService(JdbcClient db, AppProperties props, MailService mail) {
        this.db = db;
        this.props = props;
        this.mail = mail;
    }

    void sendCode(String rawEmail, String ip) {
        String email = normalise(rawEmail);
        if (count("email = ? and created_at > now() - interval '60 seconds'", email) > 0) {
            throw ApiException.tooMany("We just sent a code. Please wait a minute before asking for another.");
        }
        if (count("email = ? and created_at > now() - interval '1 hour'", email) >= 5
                || count("ip = ? and created_at > now() - interval '1 hour'", ip) >= 20) {
            throw ApiException.tooMany("Too many codes requested. Please try again in an hour.");
        }
        db.sql("delete from login_codes where created_at < now() - interval '1 day'").update();
        String code = "%06d".formatted(random.nextInt(1_000_000));
        long id = db.sql("""
                insert into login_codes (email, code_hash, ip, expires_at)
                values (?, ?, ?, now() + interval '10 minutes') returning id""")
                .params(email, hash(email, code), ip).query(Long.class).single();
        try {
            mail.sendLoginCode(email, code);
        } catch (RuntimeException e) {
            db.sql("delete from login_codes where id = ?").param(id).update();
            throw e;
        }
    }

    /** Checks the newest code for this email. Each code works once and allows five tries. */
    AppUser verifyCode(String rawEmail, String code) {
        String email = normalise(rawEmail);
        // Counting the try in the same statement that reads the code stops parallel guessing.
        var row = db.sql("""
                update login_codes set attempts = attempts + 1
                where id = (select id from login_codes where email = ? order by id desc limit 1)
                  and used_at is null and expires_at > now() and attempts < ?
                returning id, code_hash""")
                .params(email, MAX_ATTEMPTS)
                .query((rs, n) -> new Object[] {rs.getLong(1), rs.getString(2)}).optional()
                .orElseThrow(() -> ApiException.badRequest("This code has expired. Please ask for a new one."));
        if (!Hashing.matches((String) row[1], hash(email, code))) {
            throw ApiException.badRequest("That code is not right. Please check it and try again.");
        }
        int used = db.sql("update login_codes set used_at = now() where id = ? and used_at is null")
                .param(row[0]).update();
        if (used == 0) {
            throw ApiException.badRequest("This code has already been used. Please ask for a new one.");
        }
        return upsertUser(email, null);
    }

    AppUser upsertUser(String rawEmail, String name) {
        String email = normalise(rawEmail);
        String role = props.adminEmails().contains(email) ? "ADMIN" : "CUSTOMER";
        return db.sql("""
                insert into users (email, name, role) values (:email, :name, :role)
                on conflict (email) do update
                  set last_login_at = now(), role = excluded.role, name = coalesce(users.name, excluded.name)
                returning id, email, name, role""")
                .param("email", email).param("name", name, java.sql.Types.VARCHAR).param("role", role)
                .query(AppUser.class).single();
    }

    void openSession(AppUser user, HttpServletRequest request, HttpServletResponse response) {
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))));
        SecurityContextHolder.setContext(context);
        sessions.saveContext(context, request, response);
    }

    private long count(String where, String value) {
        return db.sql("select count(*) from login_codes where " + where).param(value).query(Long.class).single();
    }

    private String hash(String email, String code) {
        return Hashing.hmacSha256(props.secret(), email + "|" + code);
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase();
    }
}
