package in.maitraautomobiles.store.mail;

/** One plain-text email that waits to be sent. */
public record EmailMessage(String to, String subject, String text) {}
