package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.BookingDao;
import dao.RoomDao;
import dao.SeasonDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;
import model.Camera;
import model.NotificaClienteObserver;
import model.Prenotazione;
import model.PrenotazioneObserver;
import model.Preventivo;
import model.Stagione;
import service.AuthService;
import service.AuthorizationException;
import service.BookingService;
import service.ConflictException;
import service.MotorePrezzatura;
import service.PrezzaturaAdapter;
import service.PricingService;
import service.Sessione;
import service.ValidationException;

/**
 * Booking logic (SRS FR-08, FR-13 .. FR-18, rules R1 .. R4): client requests
 * born PENDING, staff walk-ins born CONFIRMED, availability and conflict
 * control on the room calendar.
 */
class BookingServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private BookingService bookings;
    private Sessione gestore;
    private Sessione mario;
    private Camera room;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        bookings = new BookingService(new PrezzaturaAdapter(new PricingService(), clock),
                auth.access(), clock);
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
        room = roomByNumber("101");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-13 / R1 / R4 - Richiesta del cliente
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-13, R4: la richiesta del cliente nasce PENDING con il preventivo stagionale")
    void clientRequestIsBornPendingWithSeasonalQuote() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", TODAY, TODAY.plusDays(10), 1.25));

        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        assertEquals(StatoPrenotazione.PENDING, booking.getStato());
        assertEquals(mario.getUser().getId().longValue(), booking.getIdCliente());
        assertEquals("Mario Rossi", booking.getNomeCliente());
        // 2 nights x 80.00 x 1.25
        assertEquals(0, new BigDecimal("200.00").compareTo(booking.getPrezzoCameraTotale()));
        assertNotNull(booking.getDataCreazione());

        Prenotazione stored = BookingDao.getInstance().findById(booking.getId()).orElseThrow();
        assertEquals(StatoPrenotazione.PENDING, stored.getStato());
        assertEquals(TODAY, stored.getCheckIn());
        assertEquals(TODAY.plusDays(2), stored.getCheckOut());
    }

    @Test
    @DisplayName("FR-13, R1: servono almeno 2 date valide con almeno 1 notte")
    void requestRejectsInvalidStayLength() {
        assertThrows(ValidationException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY.plusDays(2), TODAY));
        assertThrows(ValidationException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY, TODAY));
        assertThrows(ValidationException.class,
                () -> bookings.requestBooking(mario, room.getId(), null, TODAY.plusDays(2)));
        assertTrue(BookingDao.getInstance().findAll().isEmpty());
    }

    @Test
    @DisplayName("FR-13, R1: il check-in non puo' essere nel passato")
    void requestRejectsCheckInThePast() {
        assertThrows(ValidationException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY.minusDays(1), TODAY.plusDays(2)));
        // today is still a valid check-in
        assertNotNull(bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(1)));
    }

    @Test
    @DisplayName("R4: solo un CLIENTE puo' inviare una richiesta")
    void requestRequiresClientRole() {
        assertThrows(AuthorizationException.class,
                () -> bookings.requestBooking(gestore, room.getId(), TODAY, TODAY.plusDays(1)));
        assertThrows(AuthorizationException.class,
                () -> bookings.requestBooking(null, room.getId(), TODAY, TODAY.plusDays(1)));
    }

    // ------------------------------------------------------------------
    // FR-14 / R2 / R3 - Disponibilita' e conflitti
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-14, R2: due soggiorni sovrapposti sulla stessa camera non coesistono")
    void overlappingRequestOnSameRoomIsRejected() {
        bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(3));

        // identical interval
        assertThrows(ConflictException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(3)));
        // contained interval
        assertThrows(ConflictException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY.plusDays(1), TODAY.plusDays(2)));
        // partial overlap on the right
        assertThrows(ConflictException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY.plusDays(2), TODAY.plusDays(5)));
        // partial overlap on the left: a booking starting later blocks a new
        // stay that begins today and ends inside it
        Prenotazione later = insertBooking(room.getId(), TODAY.plusDays(2), TODAY.plusDays(5),
                StatoPrenotazione.CONFIRMED);
        assertThrows(ConflictException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(3)));
        BookingDao.getInstance().delete(later.getId());

        // the check-out day frees the room for the next guest
        assertNotNull(bookings.requestBooking(mario, room.getId(), TODAY.plusDays(3), TODAY.plusDays(5)));
        assertEquals(2, BookingDao.getInstance().findAll().size());
    }

    @Test
    @DisplayName("R3: PENDING, CONFIRMED e CHECKED_IN occupano la camera")
    void blockingStatesOccupyTheRoom() {
        for (StatoPrenotazione stato : List.of(StatoPrenotazione.PENDING,
                StatoPrenotazione.CONFIRMED, StatoPrenotazione.CHECKED_IN)) {
            Prenotazione busy = insertBooking(room.getId(), TODAY, TODAY.plusDays(2), stato);
            assertFalse(bookings.isAvailable(room.getId(), TODAY, TODAY.plusDays(2)),
                    "stato " + stato + " deve bloccare la camera");
            assertThrows(ConflictException.class,
                    () -> bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2)),
                    "stato " + stato + " deve generare un conflitto");
            BookingDao.getInstance().delete(busy.getId());
        }
    }

    @Test
    @DisplayName("R3: CANCELLED, REJECTED e CHECKED_OUT liberano la camera")
    void freedStatesReleaseTheRoom() {
        for (StatoPrenotazione stato : List.of(StatoPrenotazione.CANCELLED,
                StatoPrenotazione.REJECTED, StatoPrenotazione.CHECKED_OUT)) {
            Prenotazione freed = insertBooking(room.getId(), TODAY, TODAY.plusDays(2), stato);
            assertTrue(bookings.isAvailable(room.getId(), TODAY, TODAY.plusDays(2)),
                    "stato " + stato + " deve liberare la camera");
            assertNotNull(bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2)));
            clearBookings();
        }
    }

    @Test
    @DisplayName("R2: la camera in manutenzione non e' prenotabile")
    void maintenanceRoomIsNotBookable() {
        room.setStato(StatoCamera.MAINTENANCE);
        RoomDao.getInstance().update(room);

        assertFalse(bookings.isAvailable(room.getId(), TODAY, TODAY.plusDays(2)));
        assertThrows(ConflictException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2)));
    }

    @Test
    @DisplayName("FR-14: camera inesistente o intervallo invalido non e' disponibile")
    void availabilityRejectsInvalidInput() {
        assertFalse(bookings.isAvailable(999_999L, TODAY, TODAY.plusDays(2)));
        assertFalse(bookings.isAvailable(room.getId(), TODAY.plusDays(2), TODAY));
        assertFalse(bookings.isAvailable(room.getId(), null, null));
        assertThrows(ValidationException.class,
                () -> bookings.requestBooking(mario, 999_999L, TODAY, TODAY.plusDays(2)));
    }

    @Test
    @DisplayName("FR-14: due camere diverse possono ospitare lo stesso intervallo")
    void differentRoomsCanOverlap() {
        Camera other = roomByNumber("102");
        assertTrue(bookings.isAvailable(other.getId(), TODAY, TODAY.plusDays(3)));

        bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(3));

        assertFalse(bookings.isAvailable(room.getId(), TODAY, TODAY.plusDays(3)));
        assertTrue(bookings.isAvailable(other.getId(), TODAY, TODAY.plusDays(3)));
        assertNotNull(bookings.requestBooking(mario, other.getId(), TODAY, TODAY.plusDays(3)));
        assertFalse(bookings.isAvailable(other.getId(), TODAY, TODAY.plusDays(3)));
    }

    // ------------------------------------------------------------------
    // FR-15 / R4 - Prenotazione walk-in
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-15, R4: la prenotazione walk-in dello staff nasce direttamente CONFIRMED")
    void walkInIsBornConfirmed() {
        Prenotazione booking = bookings.walkInBooking(gestore, mario.getUser().getId(), room.getId(),
                TODAY, TODAY.plusDays(2));

        assertEquals(StatoPrenotazione.CONFIRMED, booking.getStato());
        assertNotNull(booking.getDataConferma());
        assertEquals(mario.getUser().getId().longValue(), booking.getIdCliente());
        assertEquals(0, new BigDecimal("160.00").compareTo(booking.getPrezzoCameraTotale()));

        Prenotazione stored = BookingDao.getInstance().findById(booking.getId()).orElseThrow();
        assertEquals(StatoPrenotazione.CONFIRMED, stored.getStato());
        // a walk-in is immediately ready for the check-in
        assertNotNull(bookings.walkInBooking(gestore, mario.getUser().getId(), roomByNumber("102").getId(),
                TODAY, TODAY.plusDays(1)));
    }

    @Test
    @DisplayName("FR-15: il walk-in e' riservato allo staff della reception")
    void walkInRequiresReceptionStaff() {
        assertThrows(AuthorizationException.class,
                () -> bookings.walkInBooking(mario, mario.getUser().getId(), room.getId(),
                        TODAY, TODAY.plusDays(2)));
        assertThrows(AuthorizationException.class,
                () -> bookings.walkInBooking(null, mario.getUser().getId(), room.getId(),
                        TODAY, TODAY.plusDays(2)));
        assertTrue(BookingDao.getInstance().findAll().isEmpty());
    }

    @Test
    @DisplayName("R1: anche il walk-in rispetta le regole sulle date e sulla camera")
    void walkInAppliesTheSameRules() {
        assertThrows(ValidationException.class,
                () -> bookings.walkInBooking(gestore, mario.getUser().getId(), room.getId(),
                        TODAY.minusDays(1), TODAY.plusDays(2)));
        assertThrows(ValidationException.class,
                () -> bookings.walkInBooking(gestore, 999_999L, room.getId(), TODAY, TODAY.plusDays(2)));

        bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(3));
        assertThrows(ConflictException.class,
                () -> bookings.walkInBooking(gestore, mario.getUser().getId(), room.getId(),
                        TODAY, TODAY.plusDays(3)));
    }

    // ------------------------------------------------------------------
    // FR-16 - Conferma e rifiuto della richiesta
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-16, R4: la richiesta PENDING viene confermata dal Gestore")
    void pendingRequestCanBeConfirmed() {
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        Prenotazione confirmed = bookings.confirm(gestore, booking.getId());

        assertEquals(StatoPrenotazione.CONFIRMED, confirmed.getStato());
        assertNotNull(confirmed.getDataConferma());
        assertEquals(StatoPrenotazione.CONFIRMED,
                BookingDao.getInstance().findById(booking.getId()).orElseThrow().getStato());
        // a CONFIRMED booking still occupies the room
        assertThrows(ConflictException.class,
                () -> bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2)));
    }

    @Test
    @DisplayName("FR-16: il rifiuto richiede un motivo obbligatorio salvato in note")
    void pendingRequestCanBeRejectedWithMandatoryReason() {
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        Prenotazione rejected = bookings.reject(gestore, booking.getId(), "Camera in manutenzione");

        assertEquals(StatoPrenotazione.REJECTED, rejected.getStato());
        assertEquals("respinta: Camera in manutenzione", rejected.getNota());
        assertEquals("gestore", rejected.getAnnullataDa());
        assertNotNull(rejected.getDataAnnullamento());

        Prenotazione stored = BookingDao.getInstance().findById(booking.getId()).orElseThrow();
        assertEquals(StatoPrenotazione.REJECTED, stored.getStato());
        assertTrue(stored.getNota().contains("respinta: Camera in manutenzione"));
        // a rejected request frees the room again (R3)
        assertTrue(bookings.isAvailable(room.getId(), TODAY, TODAY.plusDays(2)));
    }

    @Test
    @DisplayName("FR-16: il motivo del rifiuto e' obbligatorio")
    void rejectRequiresAReason() {
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        assertThrows(ValidationException.class, () -> bookings.reject(gestore, booking.getId(), null));
        assertThrows(ValidationException.class, () -> bookings.reject(gestore, booking.getId(), "   "));
        assertEquals(StatoPrenotazione.PENDING,
                BookingDao.getInstance().findById(booking.getId()).orElseThrow().getStato());
    }

    @Test
    @DisplayName("FR-16: conferma e rifiuto valgono solo sulle richieste PENDING")
    void decisionRequiresPendingRequest() {
        Prenotazione confirmed = bookings.walkInBooking(gestore, mario.getUser().getId(), room.getId(),
                TODAY, TODAY.plusDays(2));

        assertThrows(ConflictException.class, () -> bookings.confirm(gestore, confirmed.getId()));
        assertThrows(ConflictException.class,
                () -> bookings.reject(gestore, confirmed.getId(), "motivo"));
        assertThrows(ValidationException.class, () -> bookings.confirm(gestore, 999_999L));
    }

    @Test
    @DisplayName("FR-16: il cliente non puo' confermare o rifiutare le richieste")
    void decisionRequiresStaff() {
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        assertThrows(AuthorizationException.class, () -> bookings.confirm(mario, booking.getId()));
        assertThrows(AuthorizationException.class,
                () -> bookings.reject(mario, booking.getId(), "motivo"));
        assertEquals(StatoPrenotazione.PENDING,
                BookingDao.getInstance().findById(booking.getId()).orElseThrow().getStato());
    }

    // ------------------------------------------------------------------
    // FR-17 - Modifica delle date
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-17: date libere -> date e prezzo aggiornati, stato invariato")
    void changingDatesRepricesAndKeepsState() {
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        assertEquals(0, new BigDecimal("160.00").compareTo(booking.getPrezzoCameraTotale()));

        Prenotazione updated = bookings.changeDates(mario, booking.getId(),
                TODAY.plusDays(9), TODAY.plusDays(12));

        assertEquals(TODAY.plusDays(9), updated.getCheckIn());
        assertEquals(TODAY.plusDays(12), updated.getCheckOut());
        assertEquals(StatoPrenotazione.PENDING, updated.getStato());
        // 3 nights x 80.00
        assertEquals(0, new BigDecimal("240.00").compareTo(updated.getPrezzoCameraTotale()));

        Prenotazione stored = BookingDao.getInstance().findById(booking.getId()).orElseThrow();
        assertEquals(TODAY.plusDays(9), stored.getCheckIn());
        assertEquals(TODAY.plusDays(12), stored.getCheckOut());
        assertEquals(StatoPrenotazione.PENDING, stored.getStato());
    }

    @Test
    @DisplayName("FR-17: il periodo gia' occupato annulla la modifica mantenendo le date originali")
    void changingDatesOnBusyPeriodKeepsOriginalDates() {
        Prenotazione target = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        bookings.walkInBooking(gestore, mario.getUser().getId(), room.getId(),
                TODAY.plusDays(5), TODAY.plusDays(7));

        assertThrows(ConflictException.class,
                () -> bookings.changeDates(mario, target.getId(), TODAY.plusDays(6), TODAY.plusDays(8)));

        Prenotazione stored = BookingDao.getInstance().findById(target.getId()).orElseThrow();
        assertEquals(TODAY, stored.getCheckIn());
        assertEquals(TODAY.plusDays(2), stored.getCheckOut());
        assertEquals(StatoPrenotazione.PENDING, stored.getStato());
        // the quote is kept in memory and re-computed by the invoice (FR-24)
        assertNull(stored.getPrezzoCameraTotale());
    }

    @Test
    @DisplayName("FR-17, R1: la modifica ricalcola le date solo su prenotazioni attive e future")
    void changingDatesRequiresActiveBooking() {
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        bookings.confirm(gestore, booking.getId());
        Prenotazione confirmed = bookings.changeDates(mario, booking.getId(),
                TODAY.plusDays(3), TODAY.plusDays(5));
        assertEquals(StatoPrenotazione.CONFIRMED, confirmed.getStato());

        Prenotazione rejected = bookings.requestBooking(mario, roomByNumber("102").getId(),
                TODAY, TODAY.plusDays(2));
        bookings.reject(gestore, rejected.getId(), "motivo");
        assertThrows(ConflictException.class,
                () -> bookings.changeDates(mario, rejected.getId(), TODAY.plusDays(4), TODAY.plusDays(6)));

        assertThrows(ValidationException.class,
                () -> bookings.changeDates(mario, booking.getId(), TODAY.minusDays(3), TODAY.minusDays(1)));
    }

    @Test
    @DisplayName("FR-17: solo il proprietario o lo staff possono modificare le date")
    void changingDatesRequiresOwnerOrStaff() {
        auth.registerCliente("luigi", "luigi123", "Luigi Bianchi", "luigi@example.com");
        Sessione luigi = auth.login("luigi", "luigi123");
        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        assertThrows(AuthorizationException.class,
                () -> bookings.changeDates(luigi, booking.getId(), TODAY.plusDays(4), TODAY.plusDays(6)));
        // the reception staff may change them on behalf of the guest
        assertNotNull(bookings.changeDates(gestore, booking.getId(), TODAY.plusDays(4), TODAY.plusDays(6)));
    }

    // ------------------------------------------------------------------
    // FR-08 - Ricerca camere con preventivo
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-08: l'elenco esclude camere occupate o in manutenzione e riporta il totale")
    void availableQuotesExcludeBusyAndMaintenanceRooms() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", TODAY, TODAY.plusDays(10), 1.25));
        bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        Camera dirty = roomByNumber("105");
        dirty.setStato(StatoCamera.MAINTENANCE);
        RoomDao.getInstance().update(dirty);

        List<Preventivo> quotes = bookings.availableQuotes(TODAY, TODAY.plusDays(3), null);

        assertNull(quoteOf(quotes, "101"), "camera 101 gia' impegnata");
        assertNull(quoteOf(quotes, "105"), "camera 105 in manutenzione");
        Preventivo quote102 = quoteOf(quotes, "102");
        assertNotNull(quote102);
        assertEquals(3, quote102.getNotti());
        // 3 nights x 110.00 x 1.25
        assertEquals(0, new BigDecimal("412.50").compareTo(quote102.getTotale()));
        assertTrue(quotes.stream().allMatch(q -> !"101".equals(q.getNumeroCamera())
                && !"105".equals(q.getNumeroCamera())));

        // filter by room type
        List<Preventivo> doubles = bookings.availableQuotes(TODAY, TODAY.plusDays(3), TipologiaCamera.DOUBLE);
        assertEquals(4, doubles.size());
        assertTrue(doubles.stream().allMatch(q -> List.of("102", "103", "201", "202")
                .contains(q.getNumeroCamera())));
    }

    @Test
    @DisplayName("FR-08, FR-12: il preventivo di una singola camera mostra base, stagione e totale")
    void quoteOfASingleRoomShowsTheNightlyBreakdown() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", TODAY.plusDays(1), TODAY.plusDays(1), 1.25));

        Preventivo quote = bookings.quoteForRoom(room.getId(), TODAY, TODAY.plusDays(3));

        assertEquals("101", quote.getNumeroCamera());
        assertEquals(3, quote.getNotti());
        assertEquals(0, new BigDecimal("80.00").compareTo(quote.getRighe().get(0).prezzo()));
        assertEquals(0, new BigDecimal("100.00").compareTo(quote.getRighe().get(1).prezzo()));
        assertEquals(0, new BigDecimal("260.00").compareTo(quote.getTotale()));
        assertThrows(ValidationException.class,
                () -> bookings.quoteForRoom(999_999L, TODAY, TODAY.plusDays(2)));
    }

    // ------------------------------------------------------------------
    // FR-18 - Observer
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-18: ogni cambio di stato viene notificato agli osservatori registrati")
    void stateChangesAreNotifiedToRegisteredObservers() {
        RecordingObserver recorder = new RecordingObserver();
        bookings.addObserver(recorder);

        Prenotazione pending = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        bookings.confirm(gestore, pending.getId());
        bookings.changeDates(mario, pending.getId(), TODAY.plusDays(4), TODAY.plusDays(6));
        Prenotazione other = bookings.requestBooking(mario, roomByNumber("102").getId(),
                TODAY, TODAY.plusDays(2));
        bookings.reject(gestore, other.getId(), "non disponibile");

        assertEquals(List.of(StatoPrenotazione.PENDING, StatoPrenotazione.CONFIRMED,
                StatoPrenotazione.CONFIRMED, StatoPrenotazione.PENDING, StatoPrenotazione.REJECTED),
                recorder.states());
        assertEquals(TODAY.plusDays(4), recorder.updates.get(2).getCheckIn());
        assertTrue(pending.getNumeroOsservatori() > 0);
    }

    @Test
    @DisplayName("FR-18: l'osservatore di notifica al cliente produce il messaggio per ogni stato")
    void clientNotificationObserverProducesMessages() {
        NotificaClienteObserver notifiche = new NotificaClienteObserver();
        bookings.addObserver(notifiche);

        Prenotazione booking = bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));
        assertEquals(1, notifiche.getConteggioNotifiche());
        assertTrue(notifiche.getUltimaNotifica().contains("richiesta ricevuta"));

        bookings.confirm(gestore, booking.getId());
        assertTrue(notifiche.getUltimaNotifica().contains("confermata"));

        Prenotazione second = bookings.requestBooking(mario, roomByNumber("102").getId(),
                TODAY, TODAY.plusDays(2));
        bookings.reject(gestore, second.getId(), "capacita' esaurita");
        assertTrue(notifiche.getUltimaNotifica().contains("respinta"));
        // request + confirmation + second request + rejection
        assertEquals(4, notifiche.getConteggioNotifiche());
        assertEquals(4, notifiche.getNotifiche().size());
        assertThrows(UnsupportedOperationException.class,
                () -> notifiche.getNotifiche().add("non modificabile"));
    }

    @Test
    @DisplayName("FR-18: un osservatore registrato riceve le notifiche solo delle prenotazioni gestite")
    void removingAnObserverStopsNotifications() {
        RecordingObserver recorder = new RecordingObserver();
        bookings.addObserver(recorder);
        bookings.removeObserver(recorder);

        bookings.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(2));

        assertTrue(recorder.updates.isEmpty());
    }

    // ------------------------------------------------------------------
    // Adapter - il servizio dipende dall'interfaccia, non dalla classe
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Adapter: la prenotazione usa il motore di prezzatura configurato")
    void bookingUsesTheConfiguredPricingEngine() {
        MotorePrezzatura stub = new MotorePrezzatura() {
            @Override
            public BigDecimal nightlyRate(Camera camera, LocalDate night) {
                return new BigDecimal("10.00");
            }

            @Override
            public BigDecimal stayTotal(Camera camera, LocalDate checkIn, LocalDate checkOut) {
                return new BigDecimal("42.00");
            }

            @Override
            public Preventivo quote(Camera camera, LocalDate checkIn, LocalDate checkOut) {
                return new Preventivo(camera.getId(), camera.getNumero(), checkIn, checkOut,
                        LocalDateTime.now(clock),
                        List.of(new Preventivo.RigaNotte(checkIn, camera.getPrezzoBase(),
                                null, 1.00, new BigDecimal("42.00"))));
            }
        };
        BookingService custom = new BookingService(stub, auth.access(), clock);

        Prenotazione booking = custom.requestBooking(mario, room.getId(), TODAY, TODAY.plusDays(3));

        assertEquals(0, new BigDecimal("42.00").compareTo(booking.getPrezzoCameraTotale()));
        // the real engine is untouched
        assertEquals(0, new BigDecimal("240.00").compareTo(
                bookings.quoteForRoom(room.getId(), TODAY, TODAY.plusDays(3)).getTotale()));
    }

    // ------------------------------------------------------------------

    private static Preventivo quoteOf(List<Preventivo> quotes, String number) {
        return quotes.stream()
                .filter(q -> number.equals(q.getNumeroCamera()))
                .findFirst()
                .orElse(null);
    }

    private Prenotazione insertBooking(long roomId, LocalDate checkIn, LocalDate checkOut,
                                       StatoPrenotazione stato) {
        Prenotazione booking = new Prenotazione(mario.getUser().getId(), mario.getUser().getFullName(),
                roomId, checkIn, checkOut, stato, LocalDateTime.now(clock), null);
        BookingDao.getInstance().insert(booking);
        return booking;
    }

    private void clearBookings() {
        for (Prenotazione booking : BookingDao.getInstance().findAll()) {
            BookingDao.getInstance().delete(booking.getId());
        }
    }

    private Camera roomByNumber(String number) {
        return RoomDao.getInstance().findAll().stream()
                .filter(r -> number.equals(r.getNumero()))
                .findFirst()
                .orElseThrow();
    }

    /** Observer used to record every notification produced by the service. */
    private static final class RecordingObserver implements PrenotazioneObserver {

        private final List<Prenotazione> updates = new ArrayList<>();

        @Override
        public void update(Prenotazione prenotazione) {
            updates.add(prenotazione);
        }

        private List<StatoPrenotazione> states() {
            List<StatoPrenotazione> states = new ArrayList<>();
            for (Prenotazione update : updates) {
                states.add(update.getStato());
            }
            return states;
        }
    }
}
