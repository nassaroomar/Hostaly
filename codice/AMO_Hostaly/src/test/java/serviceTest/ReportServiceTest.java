package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.BookingDao;
import dao.InvoiceDao;
import dao.RoomDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.StatoFatura;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import service.AuthService;
import service.AuthorizationException;
import service.ReportService;
import service.ReportService.DashboardStats;
import service.ReportService.MonthlyRevenue;
import service.ReportService.OccupancyReport;
import service.ReportService.RoomRevenue;
import service.Sessione;
import service.ValidationException;

/**
 * Reports and statistics (SRS FR-29, FR-30, FR-31): occupancy, revenue,
 * monthly aggregation, revenue by room and operational dashboard.
 */
class ReportServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private ReportService reports;
    private Sessione admin;
    private Sessione gestore;
    private Sessione mario;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        reports = new ReportService(auth.access(), clock);
        admin = auth.login("admin", "admin123");
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-29 - Occupazione
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-29: occupazione = notti vendute / (camere vendibili * notti)")
    void occupancyRateIsComputedOnSellableRooms() {
        booking(room("101").getId(), TODAY.minusDays(2), TODAY.plusDays(2),
                StatoPrenotazione.CONFIRMED); // 2 nights inside the period
        booking(room("102").getId(), TODAY.plusDays(3), TODAY.plusDays(5),
                StatoPrenotazione.CHECKED_OUT); // 2 nights
        booking(room("103").getId(), TODAY.plusDays(9), TODAY.plusDays(12),
                StatoPrenotazione.CHECKED_IN); // 1 night inside the period
        booking(room("104").getId(), TODAY, TODAY.plusDays(3),
                StatoPrenotazione.PENDING); // ignored

        Camera closed = room("105");
        closed.setStato(StatoCamera.MAINTENANCE);
        RoomDao.getInstance().update(closed);

        OccupancyReport report = reports.computeOccupancy(TODAY, TODAY.plusDays(10));

        assertEquals(9L, report.sellableRooms());
        assertEquals(90L, report.availableRoomNights());
        assertEquals(5L, report.occupiedNights());
        assertEquals(0, new BigDecimal("5.56").compareTo(report.occupancyRate()));
    }

    @Test
    @DisplayName("FR-29: report riservato all'Admin e con intervallo valido")
    void occupancyIsAdminOnlyAndValidated() {
        assertThrows(AuthorizationException.class,
                () -> reports.occupancy(gestore, TODAY, TODAY.plusDays(2)));
        assertThrows(AuthorizationException.class,
                () -> reports.occupancy(mario, TODAY, TODAY.plusDays(2)));
        assertThrows(ValidationException.class, () -> reports.computeOccupancy(TODAY, TODAY));
        assertThrows(ValidationException.class, () -> reports.computeOccupancy(null, TODAY));
    }

    // ------------------------------------------------------------------
    // FR-30 - Ricavi
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-30: ricavi fatturati nel periodo e importo da incassare")
    void revenueAggregatesInvoices() {
        invoice("101", TODAY.atTime(10, 0), "100.00", StatoFatura.PAID);
        invoice("102", TODAY.plusDays(1).atTime(10, 0), "50.00", StatoFatura.ISSUED);
        invoice("101", TODAY.plusDays(5).atTime(10, 0), "30.00", StatoFatura.PAID);

        // both ends of the interval are included
        assertEquals(0, new BigDecimal("150.00")
                .compareTo(reports.computeRevenue(TODAY, TODAY.plusDays(1))));
        assertEquals(0, new BigDecimal("180.00")
                .compareTo(reports.computeRevenue(TODAY, TODAY.plusDays(5))));
        assertEquals(0, new BigDecimal("50.00").compareTo(reports.outstandingRevenue()));
    }

    @Test
    @DisplayName("FR-30: ricavi mensili, 12 righe anche vuote")
    void monthlyRevenueGroupsByMonthAndYear() {
        invoice("101", LocalDateTime.of(2026, 11, 20, 10, 0), "100.00", StatoFatura.PAID);
        invoice("102", LocalDateTime.of(2026, 11, 25, 10, 0), "50.00", StatoFatura.ISSUED);
        invoice("101", LocalDateTime.of(2026, 12, 1, 10, 0), "30.00", StatoFatura.PAID);
        invoice("103", LocalDateTime.of(2027, 1, 5, 10, 0), "70.00", StatoFatura.PAID);

        List<MonthlyRevenue> rows = reports.computeMonthlyRevenue(2026);

        assertEquals(12, rows.size());
        assertEquals(0, BigDecimal.ZERO.compareTo(rows.get(0).revenue()));
        assertEquals(0, new BigDecimal("150.00").compareTo(rows.get(10).revenue()));
        assertEquals(2, rows.get(10).invoiceCount());
        assertEquals(0, new BigDecimal("30.00").compareTo(rows.get(11).revenue()));
        assertThrows(ValidationException.class, () -> reports.computeMonthlyRevenue(0));
    }

    @Test
    @DisplayName("FR-30: ricavi aggregati per camera in ordine decrescente")
    void revenueByRoomAggregatesAndSorts() {
        invoice("101", TODAY.atTime(10, 0), "100.00", StatoFatura.PAID);
        invoice("102", TODAY.atTime(11, 0), "50.00", StatoFatura.ISSUED);
        invoice("101", TODAY.atTime(12, 0), "20.00", StatoFatura.PAID);

        List<RoomRevenue> rows = reports.computeRevenueByRoom();

        assertEquals(2, rows.size());
        assertEquals("101", rows.get(0).roomNumber());
        assertEquals(0, new BigDecimal("120.00").compareTo(rows.get(0).revenue()));
        assertEquals("102", rows.get(1).roomNumber());
        assertEquals(0, new BigDecimal("50.00").compareTo(rows.get(1).revenue()));
    }

    @Test
    @DisplayName("FR-30: ricavi e aggregazioni riservati all'Admin")
    void revenueReportsAreAdminOnly() {
        assertThrows(AuthorizationException.class,
                () -> reports.revenue(gestore, TODAY, TODAY));
        assertThrows(AuthorizationException.class,
                () -> reports.monthlyRevenue(gestore, 2026));
        assertThrows(AuthorizationException.class,
                () -> reports.revenueByRoom(mario));
        assertThrows(ValidationException.class,
                () -> reports.computeRevenue(TODAY.plusDays(1), TODAY));
    }

    // ------------------------------------------------------------------
    // FR-31 - Dashboard
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-31: dashboard con stati camera, arrivi, partenze e richieste pendenti")
    void dashboardSummarizesTheDay() {
        booking(room("101").getId(), TODAY, TODAY.plusDays(2), StatoPrenotazione.CONFIRMED);
        booking(room("102").getId(), TODAY, TODAY.plusDays(1), StatoPrenotazione.CHECKED_IN);
        booking(room("103").getId(), TODAY.minusDays(2), TODAY, StatoPrenotazione.CHECKED_IN);
        booking(room("104").getId(), TODAY.plusDays(1), TODAY.plusDays(3), StatoPrenotazione.PENDING);

        Camera dirty = room("101");
        dirty.setStato(StatoCamera.TO_CLEAN);
        RoomDao.getInstance().update(dirty);
        Camera closed = room("102");
        closed.setStato(StatoCamera.MAINTENANCE);
        RoomDao.getInstance().update(closed);

        DashboardStats stats = reports.dashboard(gestore);

        assertEquals(1L, stats.pendingRequests());
        assertEquals(2L, stats.arrivalsToday());
        assertEquals(1L, stats.departuresToday());
        assertEquals(2L, stats.guestsInHouse());
        assertEquals(8L, stats.availableRooms());
        assertEquals(0L, stats.occupiedRooms());
        assertEquals(1L, stats.dirtyRooms());
        assertEquals(1L, stats.maintenanceRooms());
    }

    @Test
    @DisplayName("FR-31: la dashboard e' per Gestore/Admin, non per il Cliente")
    void dashboardRequiresStaffRole() {
        assertThrows(AuthorizationException.class, () -> reports.dashboard(mario));
        assertEquals(10L, reports.dashboard(admin).availableRooms());
    }

    // ------------------------------------------------------------------
    // Fixtures
    // ------------------------------------------------------------------

    private Camera room(String number) {
        return RoomDao.getInstance().findByNumber(number).orElseThrow();
    }

    private Prenotazione booking(long roomId, LocalDate checkIn, LocalDate checkOut,
                                 StatoPrenotazione stato) {
        Prenotazione booking = new Prenotazione(mario.getUser().getId(), "Mario Rossi", roomId,
                checkIn, checkOut, stato, LocalDateTime.now(clock), null);
        BookingDao.getInstance().insert(booking);
        return booking;
    }

    private Fattura invoice(String roomNumber, LocalDateTime issueDate, String total,
                            StatoFatura stato) {
        Camera room = room(roomNumber);
        Prenotazione booking = booking(room.getId(), TODAY, TODAY.plusDays(1),
                StatoPrenotazione.CHECKED_OUT);
        Fattura invoice = new Fattura(booking.getId(), mario.getUser().getId(), "Mario Rossi",
                roomNumber, booking.getCheckIn(), booking.getCheckOut(), issueDate,
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal(total), stato);
        InvoiceDao.getInstance().insert(invoice);
        return invoice;
    }
}
