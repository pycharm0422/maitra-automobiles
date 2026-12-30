package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.Hashing;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.mail.EmailSender;
import java.security.SecureRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Emailed one-time codes. Each code works once, for 10 minutes, and allows five tries. */
@Service
class LoginCodeService {
    private static final Logger log = LoggerFactory.getLogger(LoginCodeService.class);
    private static final int MAX_ATTEMPTS = 5;
    private static final int MINUTE = 60;
    private static final int HOUR = 3600;

    private final LoginCodeRepository codes;
    private final EmailSender email;
    private final String secret;
    private final SecureRandom random = new SecureRandom();

    LoginCodeService(LoginCodeRepository codes, EmailSender email, AppProperties props) {
        this.codes = codes;
        this.email = email;
        this.secret = props.secret();
    }

    void send(String rawEmail, String ip) {
        String address = AccountService.normalise(rawEmail);
        checkLimits(address, ip);
        codes.deleteOld();
        String code = "%06d".formatted(random.nextInt(1_000_000));
        long id = codes.add(address, hash(address, code), ip);
        try {
            email.send(address, code + " is your Maitra Automobiles login code",
                    "Your login code is " + code + ".\n\nIt works for 10 minutes. If you did not ask for it, "
                            + "you can ignore this email.");
        } catch (RuntimeException e) {
            log.error("Could not send a login code", e);
            codes.delete(id);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not send the email just now. Please try again in a few minutes.");
        }
    }

    /** Throws unless this is the newest working code for the email. */
    void verify(String rawEmail, String code) {
        String address = AccountService.normalise(rawEmail);
        var stored = codes.tryNewest(address, MAX_ATTEMPTS)
                .orElseThrow(() -> ApiException.badRequest("This code has expired. Please ask for a new one."));
        if (!Hashing.matches(stored.codeHash(), hash(address, code))) {
            throw ApiException.badRequest("That code is not right. Please check it and try again.");
        }
        if (!codes.markUsed(stored.id())) {
            throw ApiException.badRequest("This code has already been used. Please ask for a new one.");
        }
    }

    private void checkLimits(String address, String ip) {
        if (codes.sentToEmail(address, MINUTE) > 0) {
            throw ApiException.tooMany("We just sent a code. Please wait a minute before asking for another.");
        }
        if (codes.sentToEmail(address, HOUR) >= 5 || codes.sentFromIp(ip, HOUR) >= 20) {
            throw ApiException.tooMany("Too many codes requested. Please try again in an hour.");
        }
    }

    private String hash(String address, String code) {
        return Hashing.hmacSha256(secret, address + "|" + code);
    }
}
