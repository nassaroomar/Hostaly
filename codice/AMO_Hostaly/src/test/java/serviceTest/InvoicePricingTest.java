package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.BookingDao;
import dao.BookingServiceLineDao;
import dao.InvoiceLineDao;
import dao.RoomDao;
import dao.SeasonDao;
import dao.ServiceDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.CategoriaServizio;
import enums.StatoFatura;
import enums.StatoPrenotazione;
import model.Camera;
import model.Fattura;
import model.Prenotazione;
import model.PrenotazioneServizio;
import model.RigaFattura;
import model.ServizioExtra;
import model.Stagione;
import service.AuthService;
import service.AuthorizationException;
import service.CheckInOutService;
import service.ConflictException;
import service.InvoiceService;
import service.PricingService;
import service.Sessione;

/**
 * Invoicing at check-out (SRS FR-24, FR-25, rule R7): the total is exactly
 * the seasonal stay plus every extra service at its snapshot price.
 */
class InvoicePricingTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private AuthService auth;
    private PricingService pricing;
    private InvoiceService invoices;
    private CheckInOutService checkInOut;
    private Sessione gestore;
    private Sessione mario;
    private Camera room;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        auth = new AuthService();
        pricing = new PricingService();
        invoices = new InvoiceService(pricing, auth.access(), clock);
        checkInOut = new CheckInOutService(invoices, auth.access(), clock);
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
        room = roomByNumber("101");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // Tariffe stagionali
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-11: la tariffa notte e' base x fattore stagione solo per le notti in stagione")
    void seasonalRateAppliesOnlyToNightsInsideTheSeason() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30), 1.25));

        // 80.00 base * 1.25 = 100.00 inside the season, 80.00 outside
        assertEquals(0, new BigDecimal("100.00").compareTo(
                pricing.nightlyRate(room, TODAY)));
        assertEquals(0, new BigDecimal("80.00").compareTo(
                pricing.nightlyRate(room, LocalDate.of(2026, 12, 1))));
        assertEquals(0, new BigDecimal("300.00").compareTo(
                pricing.stayTotal(room, TODAY, TODAY.plusDays(3))));
    }

    @Test
    @DisplayName("FR-24: le notti a tariffa diversa diventano righe separate")
    void mixedRatesProduceSeparateInvoiceLines() {
        SeasonDao.getInstance().insert(new Stagione("Fine mese", LocalDate.of(2026, 11, 21),
                LocalDate.of(2026, 11, 22), 2.00));
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        Fattura invoice = issueAtCheckOut(booking);

        // 80.00 + 160.00 + 160.00 = 400.00
        assertEquals(0, new BigDecimal("400.00").compareTo(invoice.getTotale()));
        List<RigaFattura> righe = InvoiceLineDao.getInstance().findByInvoiceId(invoice.getId());
        assertEquals(2, righe.size());
        assertEquals(RigaFattura.TIPO_ROOM, righe.get(0).getTipo());
        assertEquals(1, righe.get(0).getQuantita());
        assertEquals(0, new BigDecimal("80.00").compareTo(righe.get(0).getPrezzoUnitario()));
        assertEquals(RigaFattura.TIPO_ROOM, righe.get(1).getTipo());
        assertEquals(2, righe.get(1).getQuantita());
        assertEquals(0, new BigDecimal("160.00").compareTo(righe.get(1).getPrezzoUnitario()));
        assertEquals(0, new BigDecimal("400.00").compareTo(righe.get(0).getSubtotale()
                .add(righe.get(1).getSubtotale())));
    }

    // ------------------------------------------------------------------
    // FR-24 - Contenuto della fattura
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-24: totale = soggiorno stagionale + servizi extra a prezzo snapshot")
    void invoiceTotalIsSeasonalStayPlusSnapshotServices() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30), 1.25));
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        addServiceLine(booking, new BigDecimal("15.00"), 2);

        Fattura invoice = issueAtCheckOut(booking);

        // stay 3 * 100.00 + services 2 * 15.00
        assertEquals(0, new BigDecimal("330.00").compareTo(invoice.getTotale()));
        assertEquals(0, new BigDecimal("300.00").compareTo(invoice.getImportoCamera()));
        assertEquals(0, new BigDecimal("30.00").compareTo(invoice.getImportoServizi()));

        List<RigaFattura> righe = InvoiceLineDao.getInstance().findByInvoiceId(invoice.getId());
        assertEquals(2, righe.size());
        RigaFattura camera = righe.get(0);
        assertEquals(RigaFattura.TIPO_ROOM, camera.getTipo());
        assertEquals(3, camera.getQuantita());
        assertEquals(0, new BigDecimal("100.00").compareTo(camera.getPrezzoUnitario()));
        RigaFattura servizio = righe.get(1);
        assertEquals(RigaFattura.TIPO_SERVICE, servizio.getTipo());
        assertEquals("Navetta aeroporto", servizio.getDescrizione());
        assertEquals(2, servizio.getQuantita());
        assertEquals(0, new BigDecimal("15.00").compareTo(servizio.getPrezzoUnitario()));
        assertEquals(0, new BigDecimal("30.00").compareTo(servizio.getSubtotale()));
    }

    @Test
    @DisplayName("FR-24: una modifica del prezzo a catalogo non altera lo snapshot gia' caricato")
    void snapshotPriceSurvivesCatalogChange() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        addServiceLine(booking, new BigDecimal("15.00"), 2);
        ServizioExtra catalogo = serviceByName("Navetta aeroporto");
        catalogo.setPrezzo(new BigDecimal("25.00"));
        ServiceDao.getInstance().update(catalogo);

        Fattura invoice = issueAtCheckOut(booking);

        assertEquals(0, new BigDecimal("30.00").compareTo(invoice.getImportoServizi()));
        assertEquals(0, new BigDecimal("270.00").compareTo(invoice.getTotale()));
        List<RigaFattura> righe = InvoiceLineDao.getInstance().findByInvoiceId(invoice.getId());
        assertEquals(0, new BigDecimal("15.00").compareTo(righe.get(1).getPrezzoUnitario()));
    }

    @Test
    @DisplayName("FR-24: l'anteprima della fattura non salva nulla")
    void invoicePreviewHasNoSideEffects() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));

        Fattura anteprima = invoices.preview(booking);

        assertNotNull(anteprima);
        assertEquals(0, new BigDecimal("240.00").compareTo(anteprima.getTotale()));
        assertTrue(invoices.findAll().isEmpty());
        assertEquals(StatoPrenotazione.CONFIRMED,
                BookingDao.getInstance().findById(booking.getId()).orElseThrow().getStato());
    }

    @Test
    @DisplayName("La fattura viene emessa una sola volta per prenotazione")
    void invoiceIsIssuedOnlyOnce() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        issueAtCheckOut(booking);

        assertThrows(ConflictException.class,
                () -> invoices.issue(BookingDao.getInstance().findById(booking.getId()).orElseThrow()));
        assertEquals(1, invoices.findAll().size());
    }

    // ------------------------------------------------------------------
    // FR-25 - Incasso
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-25: l'incasso porta la fattura a PAID con data di pagamento")
    void recordPaymentMarksInvoicePaid() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        Fattura invoice = issueAtCheckOut(booking);
        assertEquals(StatoFatura.ISSUED, invoice.getStato());

        Fattura pagata = invoices.recordPayment(gestore, invoice.getId());

        assertEquals(StatoFatura.PAID, pagata.getStato());
        assertNotNull(pagata.getDataPagamento());
        assertEquals(StatoFatura.PAID, invoices.findById(invoice.getId()).getStato());
        assertThrows(ConflictException.class, () -> invoices.recordPayment(gestore, invoice.getId()));
    }

    @Test
    @DisplayName("FR-25: l'incasso e' riservato allo staff della reception")
    void recordPaymentRequiresStaff() {
        Prenotazione booking = newBooking(StatoPrenotazione.CONFIRMED, TODAY, TODAY.plusDays(3));
        Fattura invoice = issueAtCheckOut(booking);

        assertThrows(AuthorizationException.class, () -> invoices.recordPayment(mario, invoice.getId()));
        assertThrows(AuthorizationException.class, () -> invoices.recordPayment(null, invoice.getId()));
        assertEquals(StatoFatura.ISSUED, invoices.findById(invoice.getId()).getStato());
    }

    // ------------------------------------------------------------------

    /** Check-in + check-out: the invoice is issued automatically. */
    private Fattura issueAtCheckOut(Prenotazione booking) {
        checkInOut.checkIn(gestore, booking.getId());
        return checkInOut.checkOut(gestore, booking.getId());
    }

    private Prenotazione newBooking(StatoPrenotazione stato, LocalDate checkIn, LocalDate checkOut) {
        Prenotazione booking = new Prenotazione(mario.getUser().getId(), mario.getUser().getFullName(),
                room.getId(), checkIn, checkOut, stato, LocalDateTime.now(clock), null);
        BookingDao.getInstance().insert(booking);
        return booking;
    }

    /** Adds an extra service line to the booking at the given snapshot price. */
    private void addServiceLine(Prenotazione booking, BigDecimal snapshot, int quantity) {
        ServizioExtra servizio = serviceByName("Navetta aeroporto");
        PrenotazioneServizio riga = new PrenotazioneServizio();
        riga.setIdPrenotazione(booking.getId());
        riga.setIdServizio(servizio.getId());
        riga.setNomeServizio(servizio.getNome());
        riga.setCategoria(servizio.getCategoria());
        riga.setPrezzoUnitarioSnapshot(snapshot);
        riga.setQuantita(quantity);
        riga.setDataServizio(booking.getCheckIn().plusDays(1));
        riga.setAggiuntoDa("mario");
        BookingServiceLineDao.getInstance().insert(riga);
    }

    private ServizioExtra serviceByName(String name) {
        List<ServizioExtra> services = ServiceDao.getInstance().findAll();
        return services.stream()
                .filter(s -> name.equals(s.getNome()))
                .findFirst()
                .orElseGet(() -> {
                    ServizioExtra created = new ServizioExtra(name, CategoriaServizio.PARKING,
                            new BigDecimal("20.00"), "Navetta per l'aeroporto");
                    ServiceDao.getInstance().insert(created);
                    return created;
                });
    }

    private Camera roomByNumber(String number) {
        List<Camera> rooms = RoomDao.getInstance().findAll();
        return rooms.stream()
                .filter(r -> number.equals(r.getNumero()))
                .findFirst()
                .orElseThrow();
    }
}
