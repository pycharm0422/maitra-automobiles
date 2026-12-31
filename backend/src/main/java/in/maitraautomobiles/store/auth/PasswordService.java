package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Sets and checks passwords. Only a slow, salted hash is stored. */
@Service
class PasswordService {
    private static final int MAX_FOR_ACCOUNT = 5;
    private static final int MAX_FROM_IP = 30;
    private static final int BCRYPT_LIMIT = 72;

    private final UserRepository users;
    private final PasswordAttemptRepository attempts;
    private final PasswordEncoder encoder;
    private final String nobody;

    PasswordService(UserRepository users, PasswordAttemptRepository attempts, PasswordEncoder encoder) {
        this.users = users;
        this.attempts = attempts;
        this.encoder = encoder;
        this.nobody = encoder.encode("no such account");
    }

    /** Checked before a login code is used up, so a bad password does not waste the code. */
    void checkUsable(String password) {
        if (password.length() < 8) {
            throw ApiException.badRequest("Use at least 8 characters for the password.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_LIMIT) {
            throw ApiException.badRequest("The password is too long.");
        }
    }

    /** Stores the hash of a new password. Calls checkUsable and UserRepository.setPasswordHash. */
    void set(long userId, String password) {
        checkUsable(password);
        users.setPasswordHash(userId, encoder.encode(password));
    }

    /**
     * Throws unless the password is right. The answer never says whether the account exists. Calls
     * PasswordAttemptRepository.add, PasswordAttemptRepository.recentFor, PasswordAttemptRepository.recentFrom,
     * PasswordAttemptRepository.remove, UserRepository.passwordHash and PasswordAttemptRepository.clear.
     */
    void verify(Contact contact, String password, String ip) {
        // Counting the try first stops many guesses sent at the same moment.
        long attempt = attempts.add(contact, ip);
        if (attempts.recentFor(contact) > MAX_FOR_ACCOUNT || attempts.recentFrom(ip) > MAX_FROM_IP) {
            attempts.remove(attempt);
            throw ApiException.tooMany("Too many wrong passwords. Log in with a code, or try again in 15 minutes.");
        }
        var hash = users.passwordHash(contact);
        // An unknown account takes as long to answer as a real one.
        boolean right = encoder.matches(password, hash.orElse(nobody));
        if (hash.isEmpty() || !right) {
            throw ApiException.badRequest("That login and password do not match. You can also log in with a code.");
        }
        attempts.clear(contact);
    }
}
