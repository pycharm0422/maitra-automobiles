package in.maitraautomobiles.store.mail;

import org.springframework.stereotype.Component;

/** Every email of the store passes through here. It goes out from Gmail when an account is set, or else the server's way. */
@Component
class StoreEmailSender implements EmailSender {
    private final GmailSettings settings;
    private final GmailSender gmail;
    private final ServerEmail server;

    StoreEmailSender(GmailSettings settings, GmailSender gmail, ServerEmail server) {
        this.settings = settings;
        this.gmail = gmail;
        this.server = server;
    }

    /**
     * Sends one email the best way that is set up. Calls GmailSettings.current, GmailSender.send and
     * ServerEmail.send.
     */
    @Override
    public void send(String to, String subject, String text) {
        settings.current().ifPresentOrElse(account -> gmail.send(account, to, subject, text),
                () -> server.send(to, subject, text));
    }

    /** Says whether the store can send email at all. Calls GmailSettings.current and ServerEmail.ready. */
    @Override
    public boolean ready() {
        return settings.current().isPresent() || server.ready();
    }
}
