package in.maitraautomobiles.store;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class StoreApplication {
    /** Starts the server through Spring Boot. */
    public static void main(String[] args) {
        SpringApplication.run(StoreApplication.class, args);
    }
}
