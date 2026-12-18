package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.BookingServiceLineDao;
import dao.RoomDao;
import dao.ServiceDao;
import dao.UserDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.CategoriaServizio;
import model.Camera;
import model.Cliente;
import model.Prenotazione;
import model.PrenotazioneServizio;
import model.ServizioExtra;
import service.AuthService;
import service.AuthorizationException;
import service.BookingService;
import service.CheckInOutService;
import service.ConflictException;
import service.InvoiceService;
import service.PrezzaturaAdapter;
import service.PricingService;
import service.ServiceCatalogService;
import service.Sessione;
import service.ValidationException;
import util.PasswordHasher;

/**
 * Extra services on a booking (SRS FR-27, rule R8): snapshot price, active
 * booking only, service date inside the stay, owner or staff authorization.
 */
class ExtraServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private BookingService bookings;
    private ServiceCatalogService catalog;
    private Sessione admin;
    private Sessione gestore;
    private Sessione mario;
    private Camera room;
    private ServizioExtra breakfast;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        bookings = new BookingService(new PrezzaturaAdapter(new PricingService(), clock),
                auth.access(), clock);
        catalog = new ServiceCatalogService(auth.access());
        admin = auth.login("admin", "admin123");
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
        room = RoomDao.getInstance().findByNumber("101").orElseThrow();
        breakfast = ServiceDao.getInstance().findAll().stream()
                .filter(service -> service.getNome().equals("Colazione buffet"))
                .findFirst().orElseThrow();
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-27 / R8 - Aggiunta con prezzo snapshot
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-27/R8: il prezzo del catalogo viene congelato come snapshot")
    void priceIsSnapshottedWhenAdded() {
        Prenotazione booking = activeBooking();
        BigDecimal cataloguePrice = breakfast.getPrezzo();

        PrenotazioneServizio line = bookings.addExtraService(gestore, booking.getId(),
                breakfast.getId(), 2, TODAY.plusDays(1));
        assertEquals(0, cataloguePrice.compareTo(line.getPrezzoUnitarioSnapshot()));

        // the catalogue changes, the line keeps the historical price
        breakfast.setPrezzo(new BigDecimal("99.00"));
        ServiceDao.getInstance().update(breakfast);

        PrenotazioneServizio stored = BookingServiceLineDao.getInstance()
                .findByBookingId(booking.getId()).get(0);
        assertEquals(0, cataloguePrice.compareTo(stored.getPrezzoUnitarioSnapshot()));
        assertEquals(0, cataloguePrice.multiply(BigDecimal.valueOf(2)).compareTo(stored.getSubtotale()));
    }

    @Test
    @DisplayName("R8: servizi solo su prenotazioni CONFIRMED o CHECKED_IN")
    void servicesRequireActiveBooking() {
        Prenotazione pending = bookings.requestBooking(mario, room.getId(),
                TODAY.plusDays(1), TODAY.plusDays(3));

        assertThrows(ConflictException.class, () -> bookings.addExtraService(gestore,
                pending.getId(), breakfast.getId(), 1, TODAY.plusDays(1)));
    }

    @Test
    @DisplayName("R8: la data del servizio deve rientrare nel soggiorno")
    void serviceDateMustBeInsideStay() {
        Prenotazione booking = activeBooking();

        assertThrows(ValidationException.class, () -> bookings.addExtraService(gestore,
                booking.getId(), breakfast.getId(), 1, TODAY.minusDays(1)));
        assertThrows(ValidationException.class, () -> bookings.addExtraService(gestore,
                booking.getId(), breakfast.getId(), 1, booking.getCheckOut().plusDays(1)));

        // the SRS interval is [checkIn, checkOut]: both extremes are valid
        assertNotNull(bookings.addExtraService(gestore, booking.getId(), breakfast.getId(),
                1, booking.getCheckIn()));
        assertNotNull(bookings.addExtraService(gestore, booking.getId(), breakfast.getId(),
                1, booking.getCheckOut()));
    }

    @Test
    @DisplayName("R8: quantita' positiva e servizio attivo")
    void quantityAndServiceStateValidated() {
        Prenotazione booking = activeBooking();

        assertThrows(ValidationException.class, () -> bookings.addExtraService(gestore,
                booking.getId(), breakfast.getId(), 0, TODAY));

        breakfast.setAttivo(false);
        ServiceDao.getInstance().update(breakfast);
        assertThrows(ConflictException.class, () -> bookings.addExtraService(gestore,
                booking.getId(), breakfast.getId(), 1, TODAY));
    }

    // ------------------------------------------------------------------
    // FR-27 - Autorizzazioni
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-27: il cliente proprietario puo' aggiungere e rimuovere servizi")
    void ownerCanManageServices() {
        Prenotazione booking = activeBooking();

        PrenotazioneServizio line = bookings.addExtraService(mario, booking.getId(),
                breakfast.getId(), 1, TODAY);
        assertEquals(1, bookings.findServiceLines(mario, booking.getId()).size());

        assertTrue(bookings.removeExtraService(mario, booking.getId(), line.getId()));
        assertTrue(bookings.findServiceLines(mario, booking.getId()).isEmpty());
    }

    @Test
    @DisplayName("FR-27: un cliente estraneo non puo' toccare i servizi di un'altra prenotazione")
    void foreignClientCannotTouchServices() {
        Prenotazione booking = activeBooking();
        PrenotazioneServizio line = bookings.addExtraService(gestore, booking.getId(),
                breakfast.getId(), 1, TODAY);

        UserDao.getInstance().insert(new Cliente("luigi", PasswordHasher.hash("luigi123"),
                "Luigi Bianchi", "luigi@hostaly.it"));
        Sessione luigi = auth.login("luigi", "luigi123");

        assertThrows(AuthorizationException.class, () -> bookings.addExtraService(luigi,
                booking.getId(), breakfast.getId(), 1, TODAY));
        assertThrows(AuthorizationException.class, () -> bookings.removeExtraService(luigi,
                booking.getId(), line.getId()));
    }

    // ------------------------------------------------------------------
    // FR-27 - Rimozione
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-27: si rimuovono solo righe esistenti della stessa prenotazione")
    void removeRules() {
        Prenotazione first = activeBooking();
        PrenotazioneServizio line = bookings.addExtraService(gestore, first.getId(),
                breakfast.getId(), 1, TODAY);

        assertTrue(bookings.removeExtraService(gestore, first.getId(), line.getId()));
        assertThrows(ValidationException.class, () -> bookings.removeExtraService(gestore,
                first.getId(), line.getId()));

        PrenotazioneServizio otherLine = bookings.addExtraService(gestore, first.getId(),
                breakfast.getId(), 1, TODAY);
        Camera secondRoom = RoomDao.getInstance().findByNumber("102").orElseThrow();
        Prenotazione second = bookings.walkInBooking(gestore, mario.getUser().getId(),
                secondRoom.getId(), TODAY, TODAY.plusDays(2));

        assertThrows(ValidationException.class, () -> bookings.removeExtraService(gestore,
                second.getId(), otherLine.getId()));
    }

    @Test
    @DisplayName("R8: niente modifiche dopo il check-out o con fattura emessa")
    void noChangesAfterCheckout() {
        Prenotazione booking = bookings.walkInBooking(gestore, mario.getUser().getId(),
                room.getId(), TODAY, TODAY.plusDays(2));
        PrenotazioneServizio line = bookings.addExtraService(gestore, booking.getId(),
                breakfast.getId(), 1, TODAY);

        CheckInOutService checkInOut = new CheckInOutService(
                new InvoiceService(new PricingService(), auth.access(), clock), auth.access(), clock);
        checkInOut.checkIn(gestore, booking.getId());
        checkInOut.checkOut(gestore, booking.getId());

        assertThrows(ConflictException.class, () -> bookings.addExtraService(gestore,
                booking.getId(), breakfast.getId(), 1, TODAY));
        assertThrows(ConflictException.class, () -> bookings.removeExtraService(gestore,
                booking.getId(), line.getId()));
    }

    // ------------------------------------------------------------------
    // FR-28 - Catalogo servizi
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-28: il catalogo lo gestisce solo l'Admin e con dati validi")
    void catalogIsAdminOnlyAndValidated() {
        assertThrows(AuthorizationException.class, () -> catalog.add(gestore, "Spa",
                CategoriaServizio.SPA, new BigDecimal("40.00"), ""));
        assertThrows(ValidationException.class, () -> catalog.add(admin, " ",
                CategoriaServizio.SPA, new BigDecimal("40.00"), ""));
        assertThrows(ValidationException.class, () -> catalog.add(admin, "Spa",
                null, new BigDecimal("40.00"), ""));
        assertThrows(ValidationException.class, () -> catalog.add(admin, "Spa",
                CategoriaServizio.SPA, BigDecimal.ZERO, ""));

        int activeBefore = catalog.findActive().size();
        ServizioExtra created = catalog.add(admin, "Spa", CategoriaServizio.SPA,
                new BigDecimal("40.00"), "Sauna");
        assertTrue(created.isAttivo());
        assertEquals(activeBefore + 1, catalog.findActive().size());
    }

    @Test
    @DisplayName("FR-28: l'Admin modifica i dati del servizio")
    void catalogUpdateChangesFields() {
        ServizioExtra service = catalog.add(admin, "Spa", CategoriaServizio.SPA,
                new BigDecimal("40.00"), "Sauna");

        ServizioExtra updated = catalog.update(admin, service.getId(), "Spa premium",
                CategoriaServizio.SPA, new BigDecimal("55.00"), "Sauna e massaggi");
        assertEquals("Spa premium", updated.getNome());
        assertEquals(0, new BigDecimal("55.00").compareTo(catalog.get(service.getId()).getPrezzo()));
        assertEquals("Sauna e massaggi", catalog.get(service.getId()).getDescrizione());

        assertThrows(AuthorizationException.class, () -> catalog.update(gestore, service.getId(),
                "Spa", CategoriaServizio.SPA, new BigDecimal("10.00"), ""));
    }

    @Test
    @DisplayName("FR-28: sospensione solo Admin, lo snapshot storico resta valido")
    void catalogStateIsAdminOnly() {
        ServizioExtra service = catalog.add(admin, "Spa", CategoriaServizio.SPA,
                new BigDecimal("40.00"), "Sauna");
        Prenotazione booking = activeBooking();
        PrenotazioneServizio line = bookings.addExtraService(gestore, booking.getId(),
                service.getId(), 1, TODAY);

        assertThrows(AuthorizationException.class,
                () -> catalog.setActive(gestore, service.getId(), false));
        catalog.setActive(admin, service.getId(), false);

        assertFalse(catalog.get(service.getId()).isAttivo());
        assertTrue(catalog.findActive().stream().noneMatch(item -> item.getId().equals(service.getId())));
        assertEquals(1, catalog.findAll().stream()
                .filter(item -> item.getId().equals(service.getId())).count());

        PrenotazioneServizio stored = BookingServiceLineDao.getInstance()
                .findByBookingId(booking.getId()).get(0);
        assertEquals(0, line.getPrezzoUnitarioSnapshot().compareTo(stored.getPrezzoUnitarioSnapshot()));
    }

    private Prenotazione activeBooking() {
        return bookings.walkInBooking(gestore, mario.getUser().getId(), room.getId(),
                TODAY, TODAY.plusDays(3));
    }
}
