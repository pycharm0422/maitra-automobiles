package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.common.AppProperties;
import in.maitraautomobiles.store.common.StoreSettings;
import in.maitraautomobiles.store.mail.EmailSender;
import org.springframework.stereotype.Component;

/** Whether people log in with an email, a mobile number, or either. An admin chooses in the dashboard. */
@Component
public class LoginWays {
    enum Choice { BOTH, EMAIL, MOBILE }

    private static final String SETTING = "login-ways";

    private final StoreSettings settings;
    private final EmailSender mail;
    private final boolean smsReady;

    LoginWays(StoreSettings settings, EmailSender mail, AppProperties props) {
        this.settings = settings;
        this.mail = mail;
        this.smsReady = props.sms().enabled();
    }

    /** Gives what the admin chose, or both ways when nobody has chosen. Calls StoreSettings.find. */
    Choice choice() {
        return settings.find(SETTING).map(Choice::valueOf).orElse(Choice.BOTH);
    }

    /** Email stays open while no text message can be sent, because nobody could log in otherwise. Calls choice. */
    public boolean email() {
        return !smsReady || choice() != Choice.MOBILE;
    }

    /** Says whether people may log in with a mobile number. That needs a way to send text messages. Calls choice. */
    public boolean mobile() {
        return smsReady && choice() != Choice.EMAIL;
    }

    /** Throws when people may not log in with this kind of contact. Calls email and mobile. */
    void check(Contact contact) {
        if (contact.kind() == Contact.Kind.EMAIL ? !email() : !mobile()) {
            throw ApiException.badRequest(email() ? "Please log in with your email." : "Please log in with your mobile number.");
        }
    }

    /**
     * Refuses a choice that would lock everyone out, or the admin who makes it. Calls EmailSender.ready and
     * StoreSettings.save.
     */
    void change(Choice next, AppUser admin) {
        if (next == Choice.MOBILE) {
            if (!smsReady) {
                throw ApiException.badRequest("Connect an SMS company first. Until then, nobody can get a code on their phone.");
            }
            if (admin.phone() == null) {
                throw ApiException.badRequest("Add your mobile number under My account first, so that you can still log in.");
            }
        }
        if (next == Choice.EMAIL) {
            if (!mail.ready()) {
                throw ApiException.badRequest("Set up the Gmail account below first. Until then, nobody can get a code by email.");
            }
            if (admin.email() == null) {
                throw ApiException.badRequest("Add your email under My account first, so that you can still log in.");
            }
        }
        settings.save(SETTING, next.name());
    }
}
