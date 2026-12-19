package app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.vaadin.flow.spring.annotation.EnableVaadin;

/**
 * Entry point of the Hostaly web application (Spring Boot + Vaadin).
 */
@SpringBootApplication(scanBasePackages = {"app", "ui"})
@EnableVaadin("ui")
public class HostalyApplication {

    public static void main(String[] args) {
        SpringApplication.run(HostalyApplication.class, args);
    }
}
