package in.maitraautomobiles.store.mail;

import java.time.Duration;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The three queues of the store's emails. Spring makes the ones that RabbitMQ does not have yet. */
@Configuration
@OnRabbitMq
class RabbitQueues {
    /** Emails to send now. */
    static final String TO_SEND = "store.email";
    /** Emails that failed and wait a while. RabbitMQ moves each one back to TO_SEND when its time is over. */
    static final String WAITING = "store.email.waiting";
    /** Emails that failed every time. A person can read them on RabbitMQ's own page for 30 days. */
    static final String FAILED = "store.email.failed";

    /** Describes the queue that the worker reads. */
    @Bean
    Queue toSend() {
        return QueueBuilder.durable(TO_SEND).build();
    }

    /** Describes the waiting queue, which hands its emails back to TO_SEND. */
    @Bean
    Queue waiting() {
        return QueueBuilder.durable(WAITING).deadLetterExchange("").deadLetterRoutingKey(TO_SEND).build();
    }

    /** Describes the queue of the emails that nobody received. */
    @Bean
    Queue failed() {
        // Spring's own method for this takes an int, which is too small for 30 days.
        return QueueBuilder.durable(FAILED).withArgument("x-message-ttl", Duration.ofDays(30).toMillis()).build();
    }

    /** Writes emails in the queues as JSON. */
    @Bean
    MessageConverter emailsAsJson() {
        return new JacksonJsonMessageConverter();
    }
}
