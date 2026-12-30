package in.maitraautomobiles.store.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Prints emails in the server log, for trying the store without an email account. */
@Component
@ConditionalOnProperty(name = "app.mail.mode", havingValue = "log")
class LogEmailSender implements ServerEmail {
    private static final Logger log = LoggerFactory.getLogger(LogEmailSender.class);

    @Override
    public void send(String to, String subject, String text) {
        log.info("EMAIL to {}\nSubject: {}\n{}", to, subject, text);
    }

    @Override
    public boolean ready() {
        return true;
    }

    @Override
    public String name() {
        return "the server log, so nobody receives them";
    }
}
