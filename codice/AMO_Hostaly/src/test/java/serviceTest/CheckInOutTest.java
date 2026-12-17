package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.BookingDao;
import dao.InvoiceLineDao;
import dao.RoomDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.StatoFatura;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import model.RigaFattura;
import service.AuthService;
import service.AuthorizationException;
import service.CheckInOutService;
import service.ConflictException;
import service.InvoiceService;
import service.PricingService;
import service.Sessione;
import service.ValidationException;

/**
 * Check-in / check-out flow (SRS FR-21 .. FR-23, rules R6 / R7).
 */
class CheckInOutTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private InvoiceService invoices;
    private CheckInOutService service;
    private Sessione gestore;
    private Sessione admin;
    private Sessione mario;
    private Camera room;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        invoices = new InvoiceService(new PricingService(), auth.access(), clock);
        service = new CheckInOutService(invoices, auth.access(), clock);
        gestore = auth.login("gestore", "gestore123");
        admin = auth.login("admin", "admin123");
        mario = auth.login("mario", "mario123");
        room = roomByNumber("101");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-21 / FR-22 - Check-in
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-22: check-in valido -> prenotazione CHECKED_IN e camera OCCUPATA")
    void successfulCheckIn() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        Prenotazione checkedIn = service.checkIn(gestore, booking.getId());

        assertEquals(StatoPrenotazione.CHECKED_IN, checkedIn.getStato());
        assertEquals(StatoPrenotazione.CHECKED_IN, reload(booking).getStato());
        assertEquals(StatoCamera.OCCUPIED, reloadRoom().getStato());
    }

    @Test
    @DisplayName("R6: il check-in non e' consentito prima della data di check-in")
    void checkInBeforeCheckInDateIsRejected() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(2), TODAY.plusDays(5));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.checkIn(gestore, booking.getId()));

        assertTrue(ex.getMessage().contains("anticipato"));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
        assertEquals(StatoCamera.AVAILABLE, reloadRoom().getStato());
    }

    @Test
    @DisplayName("R6: sul soggiorno scaduto il check-in e' rifiutato")
    void checkInAfterStayExpiryIsRejected() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        clock.set(Instant.parse("2026-11-24T09:00:00Z"));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.checkIn(gestore, booking.getId()));

        assertTrue(ex.getMessage().contains("scaduto"));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
    }

    @Test
    @DisplayName("R6: su una camera DA_PULIRE il check-in e' vietato")
    void checkInOnDirtyRoomIsRejected() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        room.setStato(StatoCamera.TO_CLEAN);
        RoomDao.getInstance().update(room);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.checkIn(gestore, booking.getId()));

        assertTrue(ex.getMessage().contains("TO_CLEAN"));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
        assertEquals(StatoCamera.TO_CLEAN, reloadRoom().getStato());
    }

    @Test
    @DisplayName("R6: su una camera in MANUTENZIONE il check-in e' vietato")
    void checkInOnMaintenanceRoomIsRejected() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        room.setStato(StatoCamera.MAINTENANCE);
        RoomDao.getInstance().update(room);

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.checkIn(gestore, booking.getId()));

        assertTrue(ex.getMessage().contains("MAINTENANCE"));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
    }

    @Test
    @DisplayName("Il check-in richiede una prenotazione CONFIRMED (mai una PENDING)")
    void checkInRequiresConfirmedStatus() {
        Prenotazione pending = newBooking(StatoPrenotazione.PENDING, TODAY, TODAY.plusDays(2));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.checkIn(gestore, pending.getId()));

        assertTrue(ex.getMessage().contains("attesa"));
        assertEquals(StatoPrenotazione.PENDING, reload(pending).getStato());
    }

    @Test
    @DisplayName("Il cliente non puo' fare da solo il check-in (serve la reception)")
    void clientCannotCheckIn() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        assertThrows(AuthorizationException.class,
                () -> service.checkIn(mario, booking.getId()));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
    }

    @Test
    @DisplayName("Un utente non autenticato non puo' effettuare il check-in")
    void unauthenticatedCheckInIsRejected() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        assertThrows(AuthorizationException.class, () -> service.checkIn(null, booking.getId()));
    }

    @Test
    @DisplayName("Anche l'Admin puo' effettuare il check-in")
    void adminCanCheckIn() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        Prenotazione checkedIn = service.checkIn(admin, booking.getId());

        assertEquals(StatoPrenotazione.CHECKED_IN, checkedIn.getStato());
        assertEquals(StatoCamera.OCCUPIED, reloadRoom().getStato());
    }

    @Test
    @DisplayName("Il check-in su una prenotazione inesistente e' rifiutato")
    void checkInOnUnknownBookingIsRejected() {
        assertThrows(ValidationException.class, () -> service.checkIn(gestore, 999999L));
    }

    // ------------------------------------------------------------------
    // FR-23 - Check-out e fattura automatica
    // ------------------------------------------------------------------

    @Test
    @DisplayName("R7: il check-out emette la fattura, termina il soggiorno e mette la camera TO_CLEAN")
    void checkOutIssuesInvoiceAndMarksRoomDirty() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        service.checkIn(gestore, booking.getId());

        Fattura invoice = service.checkOut(gestore, booking.getId());

        assertNotNull(invoice);
        assertEquals(StatoFatura.ISSUED, invoice.getStato());
        // 3 nights * 80.00 EUR base rate (no season in November)
        assertEquals(0, new BigDecimal("240.00").compareTo(invoice.getTotale()));
        assertEquals(StatoPrenotazione.CHECKED_OUT, reload(booking).getStato());
        assertEquals(StatoCamera.TO_CLEAN, reloadRoom().getStato());
        // the invoice is persisted and unique for the booking
        Fattura stored = invoices.findByBooking(booking.getId());
        assertEquals(invoice.getId(), stored.getId());
        List<RigaFattura> righe = InvoiceLineDao.getInstance().findByInvoiceId(invoice.getId());
        assertEquals(1, righe.size());
        assertEquals(RigaFattura.TIPO_ROOM, righe.get(0).getTipo());
    }

    @Test
    @DisplayName("Il check-out non e' possibile senza check-in")
    void checkOutRequiresCheckIn() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.checkOut(gestore, booking.getId()));

        assertTrue(ex.getMessage().contains("Check-out non possibile"));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
        assertTrue(invoices.findAll().isEmpty());
    }

    @Test
    @DisplayName("Il doppio check-out e' rifiutato (fattura gia' emessa)")
    void doubleCheckOutIsRejected() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        service.checkIn(gestore, booking.getId());
        service.checkOut(gestore, booking.getId());

        assertThrows(ConflictException.class, () -> service.checkOut(gestore, booking.getId()));

        assertEquals(1, invoices.findAll().size());
    }

    @Test
    @DisplayName("Il cliente non puo' effettuare il check-out")
    void clientCannotCheckOut() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        service.checkIn(gestore, booking.getId());

        assertThrows(AuthorizationException.class, () -> service.checkOut(mario, booking.getId()));
        assertEquals(StatoPrenotazione.CHECKED_IN, reload(booking).getStato());
    }

    @Test
    @DisplayName("Dopo il check-out la camera torna prenotabile dopo la pulizia")
    void roomBecomesAvailableAfterCleaning() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        service.checkIn(gestore, booking.getId());
        service.checkOut(gestore, booking.getId());
        assertEquals(StatoCamera.TO_CLEAN, reloadRoom().getStato());

        // housekeeping (FR-09): TO_CLEAN -> AVAILABLE
        Camera cleaned = reloadRoom();
        cleaned.setStato(StatoCamera.AVAILABLE);
        RoomDao.getInstance().update(cleaned);

        assertEquals(StatoCamera.AVAILABLE, reloadRoom().getStato());
    }

    // ------------------------------------------------------------------

    private Prenotazione newBooking(StatoPrenotazione stato, LocalDate checkIn, LocalDate checkOut) {
        Prenotazione booking = new Prenotazione(mario.getUser().getId(), mario.getUser().getFullName(),
                room.getId(), checkIn, checkOut, stato, LocalDateTime.now(clock), null);
        BookingDao.getInstance().insert(booking);
        return booking;
    }

    private Prenotazione reload(Prenotazione booking) {
        return BookingDao.getInstance().findById(booking.getId()).orElseThrow();
    }

    private Camera reloadRoom() {
        return RoomDao.getInstance().findById(room.getId()).orElseThrow();
    }

    private Camera roomByNumber(String number) {
        List<Camera> rooms = RoomDao.getInstance().findAll();
        return rooms.stream()
                .filter(r -> number.equals(r.getNumero()))
                .findFirst()
                .orElseThrow();
    }
}
