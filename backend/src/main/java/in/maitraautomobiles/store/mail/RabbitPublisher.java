package in.maitraautomobiles.store.mail;

import java.time.Duration;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Puts emails in RabbitMQ's queues, and makes sure that they arrived there. */
@Component
@OnRabbitMq
class RabbitPublisher {
    /** The note on each email that counts its tries. */
    static final String TRY = "x-try";
    private static final long CONFIRM_MILLIS = 5000;

    private final RabbitTemplate rabbit;
    private final AmqpAdmin admin;

    RabbitPublisher(RabbitTemplate rabbit, AmqpAdmin admin) {
        this.rabbit = rabbit;
        this.admin = admin;
    }

    /**
     * Stores an email in a queue, and waits until RabbitMQ says that it has it. Throws when it does not. Calls
     * AmqpAdmin.initialize first, because some hosts delete a queue that was not used for weeks, and
     * RabbitTemplate.convertAndSend.
     *
     * @param number which try of this email comes next, from 1
     * @param wait how long the email stays in the queue, or null for as long as it takes
     */
    void publish(String queue, EmailMessage message, int number, Duration wait) {
        admin.initialize();
        rabbit.invoke(channel -> {
            channel.convertAndSend("", queue, message, m -> {
                m.getMessageProperties().setHeader(TRY, number);
                if (wait != null) {
                    m.getMessageProperties().setExpiration(Long.toString(wait.toMillis()));
                }
                return m;
            });
            channel.waitForConfirmsOrDie(CONFIRM_MILLIS);
            return null;
        });
    }
}
