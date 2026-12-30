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

    @Override
    public Contact.Kind kind() {
        return Contact.Kind.MOBILE;
    }

    @Override
    public void send(String to, String code) {
        sms.send(to, code + " is your Maitra Automobiles login code. It works for 10 minutes. Do not share it with anyone.");
    }
}
