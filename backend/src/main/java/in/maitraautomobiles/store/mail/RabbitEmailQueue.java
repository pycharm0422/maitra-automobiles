package in.maitraautomobiles.store.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/** Hands emails to RabbitMQ, so nobody waits for them and a failed one is tried again. */
@Component
@Primary
@OnRabbitMq
class RabbitEmailQueue implements EmailQueue {
    private static final Logger log = LoggerFactory.getLogger(RabbitEmailQueue.class);

    private final RabbitPublisher publisher;
    private final DirectEmailQueue direct;

    RabbitEmailQueue(RabbitPublisher publisher, DirectEmailQueue direct) {
        this.publisher = publisher;
        this.direct = direct;
    }

    /**
     * Puts the email in the queue. When RabbitMQ does not take it, the email goes out directly. Calls
     * RabbitPublisher.publish and DirectEmailQueue.add.
     */
    @Override
    public void add(EmailMessage message) {
        try {
            publisher.publish(RabbitQueues.TO_SEND, message, 1, null);
        } catch (RuntimeException e) {
            log.warn("RabbitMQ did not take the email \"{}\", so it is sent directly: {}", message.subject(), e.toString());
            direct.add(message);
        }
    }
}
