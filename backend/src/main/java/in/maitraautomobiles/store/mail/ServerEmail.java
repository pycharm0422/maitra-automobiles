package in.maitraautomobiles.store.mail;

/** The way of sending email that MAIL_MODE chooses. The store uses it until there is a Gmail account to send from. */
interface ServerEmail {
    void send(String to, String subject, String text);

    boolean ready();

    /** What the dashboard calls it. */
    String name();
}
