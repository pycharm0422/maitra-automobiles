package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.sms.SmsSender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnExpression("!'${app.sms.mode}'.equals('none')")
class SmsCodeSender implements CodeSender {
    private final SmsSender sms;

    SmsCodeSender(SmsSender sms) {
        this.sms = sms;
    }

    /** Says that this class reaches mobile numbers. */
    @Override
    public Contact.Kind kind() {
        return Contact.Kind.MOBILE;
    }

    /** Texts the code with a short message. Calls SmsSender.send. */
    @Override
    public void send(String to, String code) {
        sms.send(to, code + " is your Maitra Automobiles login code. It works for 10 minutes. Do not share it with anyone.");
    }
}
