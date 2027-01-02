package in.maitraautomobiles.store.mail;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Keeps a class out of the server unless RABBITMQ_URL is set, so the store also runs without RabbitMQ. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Conditional(OnRabbitMq.Check.class)
@interface OnRabbitMq {
    class Check implements Condition {
        /** Looks for the address of RabbitMQ in the settings. Spring calls it at the start. */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            return !context.getEnvironment().getProperty("app.rabbitmq-url", "").isBlank();
        }
    }
}
