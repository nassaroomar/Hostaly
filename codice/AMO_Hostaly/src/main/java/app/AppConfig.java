package app;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import service.AuthService;
import service.BookingService;
import service.CheckInOutService;
import service.InvoiceService;
import service.PrezzaturaAdapter;
import service.PricingService;
import service.ReportService;
import service.RoomService;
import service.SeasonService;
import service.ServiceCatalogService;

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

    @Bean
    public RoomService roomService(AuthService authService, Clock clock) {
        return new RoomService(authService.access(), clock);
    }

    @Bean
    public SeasonService seasonService(AuthService authService) {
        return new SeasonService(authService.access());
    }

    @Bean
    public ServiceCatalogService serviceCatalogService(AuthService authService) {
        return new ServiceCatalogService(authService.access());
    }

    @Bean
    public PricingService pricingService() {
        return new PricingService();
    }

    @Bean
    public InvoiceService invoiceService(AuthService authService, PricingService pricingService, Clock clock) {
        return new InvoiceService(pricingService, authService.access(), clock);
    }

    @Bean
    public BookingService bookingService(AuthService authService, PricingService pricingService, Clock clock) {
        return new BookingService(new PrezzaturaAdapter(pricingService, clock), authService.access(), clock);
    }

    @Bean
    public CheckInOutService checkInOutService(AuthService authService, InvoiceService invoiceService, Clock clock) {
        return new CheckInOutService(invoiceService, authService.access(), clock);
    }
}
