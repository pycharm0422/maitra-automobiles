package in.maitraautomobiles.store.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Sends each email at once and only once. The store uses it when there is no RabbitMQ, or RabbitMQ cannot be reached. */
@Component
class DirectEmailQueue implements EmailQueue {
    private static final Logger log = LoggerFactory.getLogger(DirectEmailQueue.class);

    private final EmailSender sender;

    DirectEmailQueue(EmailSender sender) {
        this.sender = sender;
    }

    /** Sends the email now, and only logs a problem. Calls EmailSender.send. */
    @Override
    public void add(EmailMessage message) {
        try {
            sender.send(message.to(), message.subject(), message.text());
        } catch (RuntimeException e) {
            log.error("Could not send the email \"{}\"", message.subject(), e);
        }
    }
}
