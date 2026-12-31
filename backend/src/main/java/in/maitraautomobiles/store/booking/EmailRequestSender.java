package in.maitraautomobiles.store.booking;

import in.maitraautomobiles.store.common.ApiException;
import in.maitraautomobiles.store.mail.EmailSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Sends payment links by email. */
@Component
class EmailRequestSender implements RequestSender {
    private static final Logger log = LoggerFactory.getLogger(EmailRequestSender.class);

    private final EmailSender email;

    EmailRequestSender(EmailSender email) {
        this.email = email;
    }

    /** Says that this class handles email. */
    @Override
    public Channel channel() {
        return Channel.EMAIL;
    }

    /**
     * Emails the message by calling EmailSender.send. Tells the admin what to do when the mail server refuses it.
     * Calls EmailSender.send.
     */
    @Override
    public String send(Booking booking, RequestMessage message) {
        try {
            email.send(booking.email(), message.subject(), message.text());
            return null;
        } catch (RuntimeException e) {
            log.error("Could not email the payment link of {}", booking.number(), e);
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "The email could not be sent. Check the Gmail account in Settings, or use WhatsApp.");
        }
    }
}
