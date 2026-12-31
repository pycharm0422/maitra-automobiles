package in.maitraautomobiles.store.mail;

/** The way of sending email that MAIL_MODE chooses. The store uses it until there is a Gmail account to send from. */
interface ServerEmail {
    /** Sends one plain-text email. Throws when it could not be sent. */
    void send(String to, String subject, String text);

    /** False while this way of sending is not set up. */
    boolean ready();

    /** What the dashboard calls it. */
    String name();
}
