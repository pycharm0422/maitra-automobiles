package in.maitraautomobiles.store.mail;

/** Sends one plain-text email. Throws when it could not be sent. */
public interface EmailSender {
    void send(String to, String subject, String text);

    /** False while no email account is set up. */
    boolean ready();
}
