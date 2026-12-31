package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.Hashing;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** One-time codes by email or SMS. Each code works once, for 10 minutes, and allows five tries. */
@Service
class LoginCodeService {
    private static final Logger log = LoggerFactory.getLogger(LoginCodeService.class);
    private static final int MAX_ATTEMPTS = 5;
    private static final int HOUR = 3600;

    private final LoginCodeRepository codes;
    private final CodeGenerator generator;
    private final Map<Contact.Kind, CodeSender> senders;
    private final AppProperties.Login limits;
    private final String secret;

    LoginCodeService(LoginCodeRepository codes, CodeGenerator generator, List<CodeSender> senders, AppProperties props) {
        this.codes = codes;
        this.generator = generator;
        this.senders = senders.stream().collect(Collectors.toMap(CodeSender::kind, Function.identity()));
        this.limits = props.login();
        this.secret = props.secret();
    }

    /**
     * Sends a code. Returns it only in development, where it is always the same, and null everywhere else. Calls
     * checkLimits, LoginCodeRepository.deleteOld, CodeGenerator.next, hash, LoginCodeRepository.add,
     * LoginCodeRepository.delete and CodeGenerator.fixed.
     */
    String send(Contact contact, String ip) {
        CodeSender sender = senders.get(contact.kind());
        if (sender == null) {
            throw ApiException.badRequest("Codes by SMS are not available yet. Please use your email.");
        }
        checkLimits(contact, ip);
        codes.deleteOld();
        String code = generator.next();
        long id = codes.add(contact.value(), hash(contact, code), ip);
        try {
            sender.send(contact.value(), code);
        } catch (RuntimeException e) {
            log.error("Could not send a login code", e);
            codes.delete(id);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "We could not send the code just now. Please try again in a few minutes.");
        }
        return generator.fixed() ? code : null;
    }

    /**
     * Makes a code that an admin sends in a message of their own. It is stored like any other code, through
     * LoginCodeRepository.add, so the login page accepts it too. The limits are for visitors and do not apply here.
     * Calls LoginCodeRepository.deleteOld, CodeGenerator.next, hash and LoginCodeRepository.add.
     */
    String issue(Contact contact) {
        codes.deleteOld();
        String code = generator.next();
        codes.add(contact.value(), hash(contact, code), "admin");
        return code;
    }

    /**
     * Throws unless this is the newest working code for the email or number. Calls LoginCodeRepository.tryNewest,
     * hash, Hashing.matches and LoginCodeRepository.markUsed.
     */
    void verify(Contact contact, String code) {
        var stored = codes.tryNewest(contact.value(), MAX_ATTEMPTS)
                .orElseThrow(() -> ApiException.badRequest("This code has expired. Please ask for a new one."));
        if (!Hashing.matches(stored.codeHash(), hash(contact, code))) {
            throw ApiException.badRequest("That code is not right. Please check it and try again.");
        }
        if (!codes.markUsed(stored.id())) {
            throw ApiException.badRequest("This code has already been used. Please ask for a new one.");
        }
    }

    /**
     * Throws when this contact or internet address has asked for too many codes. Calls LoginCodeRepository.sentTo
     * and LoginCodeRepository.sentFromIp.
     */
    private void checkLimits(Contact contact, String ip) {
        if (codes.sentTo(contact.value(), limits.resendSeconds()) > 0) {
            throw ApiException.tooMany("We just sent a code. Please wait a minute before asking for another.");
        }
        if (codes.sentTo(contact.value(), HOUR) >= limits.codesPerHour()
                || codes.sentFromIp(ip, HOUR) >= limits.codesPerHour() * 4L) {
            throw ApiException.tooMany("Too many codes requested. Please try again in an hour.");
        }
    }

    /**
     * Mixes the code with the contact and the server's secret, so a stored code cannot be read or used elsewhere.
     * Calls Hashing.hmacSha256.
     */
    private String hash(Contact contact, String code) {
        return Hashing.hmacSha256(secret, contact.value() + "|" + code);
    }
}
