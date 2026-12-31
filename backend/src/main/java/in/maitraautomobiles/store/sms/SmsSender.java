package in.maitraautomobiles.store.sms;

/**
 * Sends one text message. Throws when it could not be sent.
 * To connect an SMS company, implement this, give it a name for app.sms.mode, and allow that name in AppProperties.
 */
public interface SmsSender {
    /** Sends the message. */
    void send(String phone, String text);
}
