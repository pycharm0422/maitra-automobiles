package in.maitraautomobiles.store.auth;

import in.maitraautomobiles.store.common.AppProperties;
import java.security.SecureRandom;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Chooses how login codes are made. The fixed code exists only in the dev profile, whatever the settings say. */
@Configuration
class LoginCodeConfig {
    @Bean
    @Profile("dev & !test & !qa & !prod")
    CodeGenerator fixedCodes(AppProperties props) {
        String code = props.login().fixedCode();
        if (!code.matches("\\d{6}")) {
            throw new IllegalStateException("app.login.fixed-code must have 6 digits");
        }
        LoggerFactory.getLogger(LoginCodeConfig.class).warn("Every login code is {}. This is for development only.", code);
        return new CodeGenerator() {
            @Override
            public String next() {
                return code;
            }

            @Override
            public boolean fixed() {
                return true;
            }
        };
    }

    @Bean
    @Profile("!dev | test | qa | prod")
    CodeGenerator randomCodes() {
        SecureRandom random = new SecureRandom();
        return new CodeGenerator() {
            @Override
            public String next() {
                return "%06d".formatted(random.nextInt(1_000_000));
            }

            @Override
            public boolean fixed() {
                return false;
            }
        };
    }
}
