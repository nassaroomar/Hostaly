package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.BookingDao;
import dao.RoomDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;
import model.Camera;
import model.Prenotazione;
import service.AuthService;
import service.AuthorizationException;
import service.BookingService;
import service.ConflictException;
import service.PrezzaturaAdapter;
import service.PricingService;
import service.RoomService;
import service.Sessione;
import service.ValidationException;

/**
 * Room registry, operational states and availability (SRS FR-06, FR-07,
 * FR-08, FR-09, FR-10, rules R2 / R6 / R7).
 */
class RoomServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private RoomService rooms;
    private BookingService bookings;
    private Sessione admin;
    private Sessione gestore;
    private Sessione mario;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        rooms = new RoomService(auth.access(), clock);
        bookings = new BookingService(new PrezzaturaAdapter(new PricingService(), clock),
                auth.access(), clock);
        admin = auth.login("admin", "admin123");
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-06 - Anagrafica camere
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-06: l'Admin crea, modifica ed elimina una camera")
    void adminManagesRoomRegistry() {
        Camera created = rooms.add(admin, "401", 4, TipologiaCamera.DOUBLE,
                new BigDecimal("130.00"), 2, "Vista giardino");
        assertEquals("401", created.getNumero());
        assertEquals(StatoCamera.AVAILABLE, created.getStato());

        Camera updated = rooms.update(admin, created.getId(), "402", 4, TipologiaCamera.SUITE,
                new BigDecimal("180.00"), 3, "Angolo cottura");
        assertEquals("402", updated.getNumero());
        assertEquals(TipologiaCamera.SUITE, rooms.get(created.getId()).getTipologia());

        rooms.delete(admin, created.getId());
        assertThrows(ValidationException.class, () -> rooms.get(created.getId()));
    }

    @Test
    @DisplayName("FR-06: solo l'Admin gestisce l'anagrafica camere")
    void registryIsAdminOnly() {
        Camera room = roomByNumber("101");
        assertThrows(AuthorizationException.class, () -> rooms.add(gestore, "401", 4,
                TipologiaCamera.DOUBLE, new BigDecimal("130.00"), 2, null));
        assertThrows(AuthorizationException.class, () -> rooms.update(gestore, room.getId(), "101", 1,
                TipologiaCamera.SINGLE, new BigDecimal("80.00"), 1, null));
        assertThrows(AuthorizationException.class, () -> rooms.delete(gestore, room.getId()));
        assertThrows(AuthorizationException.class, () -> rooms.add(mario, "401", 4,
                TipologiaCamera.DOUBLE, new BigDecimal("130.00"), 2, null));
    }

    @Test
    @DisplayName("FR-06: il numero della camera e' univoco")
    void roomNumberMustBeUnique() {
        assertThrows(ConflictException.class, () -> rooms.add(admin, "101", 1,
                TipologiaCamera.SINGLE, new BigDecimal("80.00"), 1, null));

        Camera room = roomByNumber("102");
        assertThrows(ConflictException.class, () -> rooms.update(admin, room.getId(), "101", 1,
                TipologiaCamera.DOUBLE, new BigDecimal("110.00"), 2, null));
    }

    @Test
    @DisplayName("FR-06: non si elimina una camera con prenotazioni registrate")
    void roomWithBookingsCannotBeDeleted() {
        Camera room = roomByNumber("101");
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(1));
        assertNotNull(booking);

        assertThrows(ConflictException.class, () -> rooms.delete(admin, room.getId()));
        assertTrue(RoomDao.getInstance().findById(room.getId()).isPresent());
    }

    @Test
    @DisplayName("FR-06: dati anagrafici validati")
    void registryDataIsValidated() {
        assertThrows(ValidationException.class, () -> rooms.add(admin, " ", 1,
                TipologiaCamera.SINGLE, new BigDecimal("80.00"), 1, null));
        assertThrows(ValidationException.class, () -> rooms.add(admin, "401", 1,
                TipologiaCamera.SINGLE, BigDecimal.ZERO, 1, null));
        assertThrows(ValidationException.class, () -> rooms.add(admin, "401", 1,
                TipologiaCamera.SINGLE, new BigDecimal("80.00"), 0, null));
        assertThrows(ValidationException.class, () -> rooms.add(admin, "401", -1,
                TipologiaCamera.SINGLE, new BigDecimal("80.00"), 1, null));
    }

    @Test
    @DisplayName("FR-10: solo l'Admin modifica la tariffa base")
    void basePriceIsAdminOnly() {
        Camera room = roomByNumber("101");
        assertThrows(AuthorizationException.class,
                () -> rooms.setBasePrice(gestore, room.getId(), new BigDecimal("90.00")));

        rooms.setBasePrice(admin, room.getId(), new BigDecimal("90.00"));
        assertEquals(0, new BigDecimal("90.00").compareTo(rooms.get(room.getId()).getPrezzoBase()));
        assertThrows(ValidationException.class,
                () -> rooms.setBasePrice(admin, room.getId(), BigDecimal.ZERO));
    }

    // ------------------------------------------------------------------
    // FR-07 / FR-09 - Stati operativi
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-07: la manutenzione e' riservata all'Admin")
    void maintenanceIsAdminOnly() {
        Camera room = roomByNumber("101");
        assertThrows(AuthorizationException.class, () -> rooms.closeForMaintenance(gestore, room.getId()));

        assertEquals(StatoCamera.MAINTENANCE, rooms.closeForMaintenance(admin, room.getId()).getStato());
        assertThrows(AuthorizationException.class, () -> rooms.reopen(gestore, room.getId()));
        assertEquals(StatoCamera.AVAILABLE, rooms.reopen(admin, room.getId()).getStato());
    }

    @Test
    @DisplayName("FR-07/R2: manutenzione bloccata con prenotazioni attive")
    void maintenanceBlockedByActiveBooking() {
        Camera room = roomByNumber("101");
        bookings.requestBooking(mario, room.getId(), TODAY.plusDays(2), TODAY.plusDays(4));
        assertThrows(ConflictException.class, () -> rooms.closeForMaintenance(admin, room.getId()));
    }

    @Test
    @DisplayName("FR-07: OCCUPATA si cambia solo con check-in/check-out")
    void occupiedStateIsNotManuallyEditable() {
        Camera room = roomByNumber("101");
        assertThrows(ConflictException.class,
                () -> rooms.changeStatus(admin, room.getId(), StatoCamera.OCCUPIED));

        room.setStato(StatoCamera.OCCUPIED);
        RoomDao.getInstance().update(room);
        assertThrows(ConflictException.class,
                () -> rooms.changeStatus(gestore, room.getId(), StatoCamera.TO_CLEAN));
        assertThrows(ConflictException.class,
                () -> rooms.changeStatus(admin, room.getId(), StatoCamera.AVAILABLE));
    }

    @Test
    @DisplayName("FR-09: il Gestore gestisce solo lo stato di pulizia")
    void gestoreManagesHousekeeping() {
        Camera room = roomByNumber("101");
        assertEquals(StatoCamera.TO_CLEAN, rooms.markToClean(gestore, room.getId()).getStato());
        assertEquals(StatoCamera.AVAILABLE, rooms.markCleaned(gestore, room.getId()).getStato());
        assertThrows(AuthorizationException.class,
                () -> rooms.changeStatus(gestore, room.getId(), StatoCamera.MAINTENANCE));
    }

    @Test
    @DisplayName("Sincronizzazione: una prenotazione in corso porta la camera a OCCUPATA")
    void synchronizeAlignsOccupiedState() {
        Camera room = roomByNumber("101");
        Prenotazione booking = new Prenotazione(mario.getUser().getId(), "Mario Rossi", room.getId(),
                TODAY, TODAY.plusDays(2), StatoPrenotazione.CHECKED_IN, LocalDateTime.now(clock), null);
        BookingDao.getInstance().insert(booking);

        rooms.synchronizeStatus(room.getId());
        assertEquals(StatoCamera.OCCUPIED, rooms.get(room.getId()).getStato());
    }

    @Test
    @DisplayName("Sincronizzazione: DA PULIRE non viene toccata")
    void synchronizeLeavesHousekeepingStateAlone() {
        Camera room = roomByNumber("101");
        rooms.markToClean(gestore, room.getId());
        rooms.synchronizeStatus(room.getId());
        assertEquals(StatoCamera.TO_CLEAN, rooms.get(room.getId()).getStato());
    }

    // ------------------------------------------------------------------
    // FR-08 / R2 / R3 - Disponibilita'
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-08/R2: la disponibilita' esclude manutenzione e soggiorni sovrapposti")
    void availabilityFollowsBookingsAndMaintenance() {
        Camera room = roomByNumber("101");
        assertTrue(rooms.isAvailable(room.getId(), TODAY, TODAY.plusDays(2), null));

        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        assertFalse(rooms.isAvailable(room.getId(), TODAY.plusDays(1), TODAY.plusDays(3), null));
        assertTrue(rooms.isAvailable(room.getId(), TODAY.plusDays(1), TODAY.plusDays(3), booking.getId()));

        Camera other = roomByNumber("102");
        rooms.closeForMaintenance(admin, other.getId());
        assertFalse(rooms.isAvailable(other.getId(), TODAY, TODAY.plusDays(1), null));
        assertTrue(rooms.findAvailable(TipologiaCamera.DOUBLE, TODAY, TODAY.plusDays(1)).stream()
                .noneMatch(candidate -> candidate.getId() == other.getId()));
    }

    @Test
    @DisplayName("FR-08: intervallo date non valido rifiutato")
    void invalidRangeIsRejected() {
        Camera room = roomByNumber("101");
        assertThrows(ValidationException.class,
                () -> rooms.isAvailable(room.getId(), TODAY.plusDays(2), TODAY, null));
        assertThrows(ValidationException.class,
                () -> rooms.isAvailable(room.getId(), null, TODAY, null));
    }

    private Camera roomByNumber(String number) {
        return rooms.findByNumber(number);
    }
}
