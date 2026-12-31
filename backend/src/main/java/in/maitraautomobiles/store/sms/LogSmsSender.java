package in.maitraautomobiles.store.sms;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Prints text messages in the server log, for trying the store without an SMS account. */
@Component
@ConditionalOnProperty(name = "app.sms.mode", havingValue = "log")
class LogSmsSender implements SmsSender {
    private static final Logger log = LoggerFactory.getLogger(LogSmsSender.class);

    /** Prints the text message in the log. */
    @Override
    public void send(String phone, String text) {
        log.info("SMS to {}\n{}", phone, text);
    }
}
