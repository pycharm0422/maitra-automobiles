package in.maitraautomobiles.store.payment;

import in.maitraautomobiles.store.common.AppProperties;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;

/** Keeps a class out of the server unless payments run in this mode, so the pretend payments cannot exist beside real ones. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Conditional(OnPaymentMode.Check.class)
@interface OnPaymentMode {
    /** Names the mode, "demo" or "razorpay". */
    String value();

    class Check implements Condition {
        /** Compares the store's mode with the one that the class asks for. Spring calls it at the start. */
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            var env = context.getEnvironment();
            String mode = AppProperties.Payments.choose(env.getProperty("app.payments.mode", ""),
                    env.getProperty("app.payments.key-id", ""));
            return mode.equals(metadata.getAnnotationAttributes(OnPaymentMode.class.getName()).get("value"));
        }
    }
}
