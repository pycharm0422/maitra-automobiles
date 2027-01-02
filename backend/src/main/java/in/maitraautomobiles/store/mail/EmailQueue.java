package in.maitraautomobiles.store.mail;

/** Takes emails that should reach somebody without anyone waiting for it. Login codes do not go through here. */
public interface EmailQueue {
    /** Takes one email. Never throws, because a booking must stand even when its email fails. */
    void add(EmailMessage message);
}
