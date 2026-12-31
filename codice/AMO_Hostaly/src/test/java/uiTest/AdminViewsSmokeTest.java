package uiTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

import app.AppConfig;
import service.AuthService;
import service.ReportService;
import service.RoomService;
import service.SeasonService;
import service.ServiceCatalogService;
import ui.view.admin.AdminHomeView;
import ui.view.admin.AdminRatesView;
import ui.view.admin.AdminReportsView;
import ui.view.admin.AdminRoomsView;
import ui.view.admin.AdminServicesView;
import ui.view.admin.AdminStaffView;

/**
 * Verifies that every admin view can be instantiated with the Spring beans
 * declared in {@link AppConfig}.
 */
class AdminViewsSmokeTest {

    @Test
    void adminViewsCanBeCreated() {
        AppConfig config = new AppConfig();
        AuthService auth = config.authService();
        ReportService reports = config.reportService(auth, config.clock());
        RoomService rooms = config.roomService(auth, config.clock());
        SeasonService seasons = config.seasonService(auth);
        ServiceCatalogService catalog = config.serviceCatalogService(auth);

        assertNotNull(new AdminHomeView(auth, reports));
        assertNotNull(new AdminRoomsView(auth, rooms));
        assertNotNull(new AdminRatesView(auth, rooms, seasons));
        assertNotNull(new AdminStaffView(auth));
        assertNotNull(new AdminServicesView(auth, catalog));
        assertNotNull(new AdminReportsView(auth, reports));
    }
}
