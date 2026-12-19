package app;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import service.AuthService;
import service.ReportService;

/**
 * Beans shared by every Vaadin view: a single AuthService keeps the
 * in-memory sessions consistent across views and the injectable Clock keeps
 * the date-dependent services testable (SRS NFR-05).
 */
@Configuration
public class AppConfig {

    @Bean
    public AuthService authService() {
        return new AuthService();
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    @Bean
    public ReportService reportService(AuthService authService, Clock clock) {
        return new ReportService(authService.access(), clock);
    }
}
