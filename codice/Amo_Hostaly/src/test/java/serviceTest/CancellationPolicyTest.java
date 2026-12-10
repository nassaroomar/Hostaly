package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import model.EsitoCancellazione;
import model.Fattura;
import model.Prenotazione;
import service.AuthService;
import service.AuthorizationException;
import service.CancellationPolicyService;
import service.CheckInOutService;
import service.ConflictException;
import service.InvoiceService;
import service.PricingService;
import service.Sessione;
import service.ValidationException;

/**
 * Cancellation policy (SRS FR-19, FR-20, FR-34, rule R5): free of charge
 * until 24 hours before check-in (15:00) or for PENDING requests, first
 * night penalty for late cancellations.
 */
class CancellationPolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private InvoiceService invoices;
    private CheckInOutService checkInOut;
    private CancellationPolicyService policy;
    private Sessione gestore;
    private Sessione mario;
    private Camera room;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        PricingService pricing = new PricingService();
        invoices = new InvoiceService(pricing, auth.access(), clock);
        checkInOut = new CheckInOutService(invoices, auth.access(), clock);
        policy = new CancellationPolicyService(pricing, invoices, auth.access(), clock);
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
        room = roomByNumber("101");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-19 / R5 - Soglia delle 24 ore
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Scadenza cancellazione gratuita = check-in ore 15:00 - 24h")
    void freeCancellationDeadlineIs24HoursBeforeCheckIn() {
        assertEquals(LocalDateTime.of(2026, 6, 10, 15, 0).minusHours(24),
                CancellationPolicyService.freeCancellationDeadline(LocalDate.of(2026, 6, 10)));

        assertTrue(policy.isFreeCancellationAt(LocalDate.of(2026, 6, 10),
                LocalDateTime.of(2026, 6, 9, 14, 59)));
        assertFalse(policy.isFreeCancellationAt(LocalDate.of(2026, 6, 10),
                LocalDateTime.of(2026, 6, 9, 15, 0)));
        assertFalse(policy.isFreeCancellationAt(LocalDate.of(2026, 6, 10),
                LocalDateTime.of(2026, 6, 9, 16, 0)));
    }

    @Test
    @DisplayName("FR-19: cancellazione oltre le 24h di anticipo -> gratuita, nessuna fattura")
    void cancelMoreThan24HoursAheadIsFree() {
        // check-in lunedi 23/11, scadenza domenica 22/11 ore 15:00
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(3), TODAY.plusDays(5));

        EsitoCancellazione esito = policy.cancel(mario, booking.getId(), "piani cambiati");

        assertTrue(esito.isGratuito());
        assertEquals(0, esito.getPenale().signum());
        Prenotazione stored = reload(booking);
        assertEquals(StatoPrenotazione.CANCELLED, stored.getStato());
        assertEquals(0, stored.calcolaPenale().signum());
        assertEquals("mario", stored.getAnnullataDa());
        assertNotNull(stored.getDataAnnullamento());
        assertTrue(stored.getNota().contains("annullata: piani cambiati"));
        assertTrue(invoices.findAll().isEmpty());
    }

    @Test
    @DisplayName("FR-19: cancellazione entro le 24h -> penale pari alla prima notte + fattura")
    void cancelWithin24HoursAppliesFirstNightPenalty() {
        // check-in sabato 21/11 ore 15:00, scadenza venerdi 20/11 ore 15:00
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(1), TODAY.plusDays(3));
        clock.set(Instant.parse("2026-11-20T15:30:00Z")); // 16:30 Europe/Rome

        EsitoCancellazione esito = policy.cancel(mario, booking.getId(), "urgenza");

        assertFalse(esito.isGratuito());
        assertEquals(0, new BigDecimal("80.00").compareTo(esito.getPenale()));
        assertTrue(esito.getMessaggio().contains("penale"));
        Prenotazione stored = reload(booking);
        assertEquals(StatoPrenotazione.CANCELLED, stored.getStato());
        assertEquals(0, new BigDecimal("80.00").compareTo(stored.calcolaPenale()));
        assertEquals("mario", stored.getAnnullataDa());

        // FR-19: the penalty lives in the invoices.penalty column (the data
        // model documents only ROOM / SERVICE line kinds), state ISSUED
        Fattura invoice = invoices.findByBooking(booking.getId());
        assertEquals(StatoFatura.ISSUED, invoice.getStato());
        assertEquals(0, new BigDecimal("80.00").compareTo(invoice.getPenale()));
        assertEquals(0, new BigDecimal("80.00").compareTo(invoice.getTotale()));
        assertTrue(InvoiceLineDao.getInstance().findByInvoiceId(invoice.getId()).isEmpty());
    }

    @Test
    @DisplayName("FR-19: una richiesta mai confermata (PENDING) si annulla sempre gratis")
    void pendingRequestIsAlwaysFreeToCancel() {
        clock.set(Instant.parse("2026-11-20T15:30:00Z")); // inside the 24h window
        Prenotazione booking = newBooking(StatoPrenotazione.PENDING,
                TODAY.plusDays(1), TODAY.plusDays(3));

        EsitoCancellazione esito = policy.cancel(mario, booking.getId(), "ripensato");

        assertTrue(esito.isGratuito());
        assertEquals(0, esito.getPenale().signum());
        assertEquals(StatoPrenotazione.CANCELLED, reload(booking).getStato());
        assertTrue(invoices.findAll().isEmpty());
    }

    // ------------------------------------------------------------------
    // FR-20 - Anteprima dell'esito
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-20: l'anteprima mostra la penale esatta senza modificare nulla")
    void previewShowsExactPenaltyWithoutChangingAnything() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(1), TODAY.plusDays(3));
        clock.set(Instant.parse("2026-11-20T15:30:00Z"));

        EsitoCancellazione anteprima = policy.preview(mario, booking.getId());

        assertFalse(anteprima.isGratuito());
        assertEquals(0, new BigDecimal("80.00").compareTo(anteprima.getPenale()));
        // no side effects: still CONFIRMED, no invoice, no penalty recorded
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
        assertEquals(0, reload(booking).calcolaPenale().signum());
        assertTrue(invoices.findAll().isEmpty());
    }

    @Test
    @DisplayName("FR-20: l'anteprima di una cancellazione gratuita riporta penale zero")
    void previewOfFreeCancellationReportsZeroPenalty() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(3), TODAY.plusDays(5));

        EsitoCancellazione anteprima = policy.preview(mario, booking.getId());

        assertTrue(anteprima.isGratuito());
        assertEquals(0, anteprima.getPenale().signum());
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
    }

    // ------------------------------------------------------------------
    // Vincoli di stato e di ownership
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Non si puo' annullare una prenotazione gia' in corso (CHECKED_IN)")
    void cannotCancelCheckedInBooking() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        checkInOut.checkIn(gestore, booking.getId());

        assertThrows(ConflictException.class,
                () -> policy.cancel(mario, booking.getId(), ""));
        assertEquals(StatoPrenotazione.CHECKED_IN, reload(booking).getStato());
    }

    @Test
    @DisplayName("Non si puo' annullare due volte")
    void cannotCancelTwice() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(3), TODAY.plusDays(5));
        policy.cancel(mario, booking.getId(), "");

        assertThrows(ConflictException.class,
                () -> policy.cancel(mario, booking.getId(), ""));
        assertEquals(StatoPrenotazione.CANCELLED, reload(booking).getStato());
    }

    @Test
    @DisplayName("Un cliente non puo' annullare la prenotazione di un altro cliente")
    void anotherClientCannotCancel() {
        auth.registerCliente("luigi", "password1", "Luigi Verdi", "luigi@hostaly.it");
        Sessione luigi = auth.login("luigi", "password1");
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(3), TODAY.plusDays(5));

        assertThrows(AuthorizationException.class,
                () -> policy.cancel(luigi, booking.getId(), ""));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
    }

    @Test
    @DisplayName("Lo staff puo' annullare al posto del cliente")
    void staffCanCancelOnBehalfOfClient() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(3), TODAY.plusDays(5));

        EsitoCancellazione esito = policy.cancel(gestore, booking.getId(), "richiesta telefono");

        assertTrue(esito.isGratuito());
        Prenotazione stored = reload(booking);
        assertEquals(StatoPrenotazione.CANCELLED, stored.getStato());
        assertEquals("gestore", stored.getAnnullataDa());
        assertTrue(stored.getNota().contains("richiesta telefono"));
    }

    @Test
    @DisplayName("Un utente non autenticato non puo' annullare")
    void unauthenticatedCannotCancel() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(3), TODAY.plusDays(5));

        assertThrows(AuthorizationException.class, () -> policy.cancel(null, booking.getId(), ""));
        assertThrows(AuthorizationException.class, () -> policy.preview(null, booking.getId()));
    }

    @Test
    @DisplayName("La cancellazione di una prenotazione inesistente e' rifiutata")
    void cancelOnUnknownBookingIsRejected() {
        assertThrows(ValidationException.class, () -> policy.cancel(mario, 999999L, ""));
    }

    // ------------------------------------------------------------------
    // FR-34 - No-show
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-34: il no-show e' una cancellazione tardiva con penale prima notte")
    void noShowAppliesFirstNightPenalty() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(1), TODAY.plusDays(3));
        // still inside the free window (10:00 < 15:00 deadline), but a
        // no-show is always penalised (FR-34)

        EsitoCancellazione esito = policy.recordNoShow(gestore, booking.getId());

        assertFalse(esito.isGratuito());
        assertEquals(0, new BigDecimal("80.00").compareTo(esito.getPenale()));
        Prenotazione stored = reload(booking);
        assertEquals(StatoPrenotazione.CANCELLED, stored.getStato());
        assertEquals(0, new BigDecimal("80.00").compareTo(stored.calcolaPenale()));
        assertTrue(stored.getNota().contains("No-Show"));
        assertEquals(StatoFatura.ISSUED, invoices.findByBooking(booking.getId()).getStato());
        // the room was never occupied: nothing to release
        assertEquals(StatoCamera.AVAILABLE, reloadRoom().getStato());
    }

    @Test
    @DisplayName("FR-34: il no-show e' registrabile solo dallo staff")
    void noShowRequiresStaff() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED,
                TODAY.plusDays(1), TODAY.plusDays(3));

        assertThrows(AuthorizationException.class, () -> policy.recordNoShow(mario, booking.getId()));
        assertEquals(StatoPrenotazione.CONFIRMED, reload(booking).getStato());
    }

    @Test
    @DisplayName("FR-34: il no-show non e' registrabile su prenotazioni non CONFIRMED")
    void noShowRequiresConfirmedStatus() {
        Prenotazione pending = newBooking(StatoPrenotazione.PENDING,
                TODAY.plusDays(1), TODAY.plusDays(3));

        assertThrows(ConflictException.class, () -> policy.recordNoShow(gestore, pending.getId()));
        assertEquals(StatoPrenotazione.PENDING, reload(pending).getStato());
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
