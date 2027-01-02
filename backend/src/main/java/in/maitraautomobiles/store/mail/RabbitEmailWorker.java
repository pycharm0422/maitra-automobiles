package in.maitraautomobiles.store.mail;

import in.maitraautomobiles.store.common.AppProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

/** Takes emails out of the queue and sends them. It tries a failing one 12 times, five minutes apart, so for about an hour. */
@Component
@OnRabbitMq
class RabbitEmailWorker {
    static final int TRIES = 12;
    private static final Logger log = LoggerFactory.getLogger(RabbitEmailWorker.class);

    private final EmailSender sender;
    private final RabbitPublisher publisher;
    private final Duration wait;

    /** Reads the time between two tries from the settings. */
    RabbitEmailWorker(EmailSender sender, RabbitPublisher publisher, AppProperties props) {
        this.sender = sender;
        this.publisher = publisher;
        this.wait = props.mail().retryWait();
    }

    /**
     * Sends one email. Spring calls it for each one in the queue, and takes it off the queue when this returns. If
     * RabbitMQ is lost meanwhile, the email stays and comes again. Calls EmailSender.send and keep.
     */
    @RabbitListener(queues = RabbitQueues.TO_SEND)
    void send(@Payload EmailMessage message, @Header(name = RabbitPublisher.TRY, defaultValue = "1") int number) {
        try {
            sender.send(message.to(), message.subject(), message.text());
        } catch (RuntimeException e) {
            keep(message, number, e);
        }
    }

    /** Puts a failed email aside for the next try, or for a person after the last one. Calls RabbitPublisher.publish. */
    private void keep(EmailMessage message, int number, RuntimeException problem) {
        if (number < TRIES) {
            log.warn("Try {} of {} for the email \"{}\" failed: {}", number, TRIES, message.subject(), problem.toString());
            publisher.publish(RabbitQueues.WAITING, message, number + 1, wait);
        } else {
            log.error("Gave up on the email \"{}\". It is in the queue {}", message.subject(), RabbitQueues.FAILED, problem);
            publisher.publish(RabbitQueues.FAILED, message, number, null);
        }
    }
}
