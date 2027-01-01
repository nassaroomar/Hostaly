package uiTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

import app.AppConfig;
import service.AuthService;
import service.BookingService;
import service.CheckInOutService;
import service.InvoiceService;
import service.ReportService;
import service.RoomService;
import ui.view.gestore.GestoreBookingsView;
import ui.view.gestore.GestoreCheckInOutView;
import ui.view.gestore.GestoreHomeView;
import ui.view.gestore.GestoreInvoicesView;
import ui.view.gestore.GestoreRoomsView;

/**
 * Verifies that every reception (GESTORE) view can be instantiated with the
 * Spring beans declared in {@link AppConfig}.
 */
class GestoreViewsSmokeTest {

    @Test
    void gestoreViewsCanBeCreated() {
        AppConfig config = new AppConfig();
        AuthService auth = config.authService();
        ReportService reports = config.reportService(auth, config.clock());
        RoomService rooms = config.roomService(auth, config.clock());
        BookingService bookings = config.bookingService(auth, config.pricingService(), config.clock());
        InvoiceService invoices = config.invoiceService(auth, config.pricingService(), config.clock());
        CheckInOutService checkInOut = config.checkInOutService(auth, invoices, config.clock());

        assertNotNull(new GestoreHomeView(auth, reports, bookings, rooms, invoices));
        assertNotNull(new GestoreBookingsView(auth, bookings, rooms));
        assertNotNull(new GestoreCheckInOutView(auth, bookings, checkInOut, rooms));
        assertNotNull(new GestoreRoomsView(auth, rooms));
        assertNotNull(new GestoreInvoicesView(auth, invoices));
    }
}
