package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.RoomDao;
import dao.SeasonDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import model.Camera;
import model.Preventivo;
import model.Stagione;
import service.MotorePrezzatura;
import service.PrezzaturaAdapter;
import service.PricingService;
import service.ValidationException;

/**
 * Pricing engine and quote generation (SRS FR-08, FR-10, FR-11, FR-12):
 * nightly rate = base price x season factor, and the analytical quote of a
 * stay on a specific date range.
 *
 * The engine is consumed through the {@link MotorePrezzatura} contract,
 * obtained from {@link PricingService} by the {@link PrezzaturaAdapter}
 * (Adapter pattern).
 */
class PreventivoTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 20);

    private TestClock clock;
    private PricingService engine;
    private MotorePrezzatura pricing;
    private Camera room;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        clock = new TestClock();
        engine = new PricingService();
        pricing = new PrezzaturaAdapter(engine, clock);
        room = roomByNumber("101");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-11 - Fattore stagione
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-11: ogni notte vale base x fattore stagione, solo se ricade in stagione")
    void quoteAppliesBaseTimesSeasonFactorNightByNight() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", LocalDate.of(2026, 11, 21),
                LocalDate.of(2026, 11, 22), 1.25));

        Preventivo quote = pricing.quote(room, TODAY, TODAY.plusDays(3));

        assertEquals(3, quote.getNotti());
        Preventivo.RigaNotte fuoriStagione = quote.getRighe().get(0);
        Preventivo.RigaNotte inStagione = quote.getRighe().get(1);

        // night outside the season: factor 1.00
        assertNull(fuoriStagione.stagione());
        assertEquals(1.00, fuoriStagione.fattoreStagione());
        assertEquals(0, new BigDecimal("80.00").compareTo(fuoriStagione.prezzo()));

        // night inside the season: 80.00 x 1.25 = 100.00
        assertEquals("Autunno", inStagione.stagione());
        assertEquals(1.25, inStagione.fattoreStagione());
        assertEquals(0, new BigDecimal("100.00").compareTo(inStagione.prezzo()));
        assertTrue(inStagione.inStagione());

        // the documented formula holds for every night of the quote
        for (Preventivo.RigaNotte riga : quote.getRighe()) {
            BigDecimal atteso = riga.prezzoBase()
                    .multiply(BigDecimal.valueOf(riga.fattoreStagione()))
                    .setScale(2, RoundingMode.HALF_UP);
            assertEquals(0, atteso.compareTo(riga.prezzo()),
                    "riga " + riga.data() + " deve rispettare base x fattore");
        }

        // 80.00 + 100.00 + 100.00
        assertEquals(0, new BigDecimal("280.00").compareTo(quote.getTotale()));
    }

    @Test
    @DisplayName("FR-11: senza stagione attiva il preventivo usa il prezzo base")
    void quoteOutsideSeasonUsesBasePrice() {
        Preventivo quote = pricing.quote(room, TODAY, TODAY.plusDays(2));

        assertEquals(2, quote.getRighe().size());
        for (Preventivo.RigaNotte riga : quote.getRighe()) {
            assertNull(riga.stagione());
            assertEquals(1.00, riga.fattoreStagione());
            assertEquals(0, new BigDecimal("80.00").compareTo(riga.prezzo()));
        }
        assertEquals(0, new BigDecimal("160.00").compareTo(quote.getTotale()));
    }

    // ------------------------------------------------------------------
    // FR-10 - Tariffa base aggiornata
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-10: una nuova tariffa base viene usata immediatamente nei preventivi")
    void quoteUsesTheUpdatedBasePrice() {
        room.setPrezzoBase(new BigDecimal("95.00"));
        RoomDao.getInstance().update(room);
        Camera updated = RoomDao.getInstance().findById(room.getId()).orElseThrow();

        Preventivo quote = pricing.quote(updated, TODAY, TODAY.plusDays(2));

        assertEquals(0, new BigDecimal("95.00").compareTo(quote.getRighe().get(0).prezzoBase()));
        assertEquals(0, new BigDecimal("190.00").compareTo(quote.getTotale()));
    }

    // ------------------------------------------------------------------
    // Coerenza del preventivo
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Il totale del preventivo coincide con la somma delle notti e con il soggiorno")
    void quoteTotalMatchesTheNightlySumAndTheStayTotal() {
        SeasonDao.getInstance().insert(new Stagione("Fine mese", LocalDate.of(2026, 11, 21),
                LocalDate.of(2026, 11, 21), 2.00));

        Preventivo quote = pricing.quote(room, TODAY, TODAY.plusDays(4));

        BigDecimal somma = BigDecimal.ZERO;
        for (Preventivo.RigaNotte riga : quote.getRighe()) {
            somma = somma.add(riga.prezzo());
        }
        assertEquals(0, somma.compareTo(quote.getTotale()));
        assertEquals(0, engine.stayTotal(room, TODAY, TODAY.plusDays(4)).compareTo(quote.getTotale()));
        assertEquals(4, quote.getNotti());
        assertTrue(quote.rigaPerData(LocalDate.of(2026, 11, 21)) != null, "notte in stagione attesa");
        assertNull(quote.rigaPerData(LocalDate.of(2026, 12, 1)));
    }

    @Test
    @DisplayName("Il preventivo riporta camera, intervallo e data di calcolo")
    void quoteCarriesRoomDatesAndTimestamp() {
        Preventivo quote = pricing.quote(room, TODAY, TODAY.plusDays(2));

        assertEquals(room.getId(), quote.getIdCamera());
        assertEquals("101", quote.getNumeroCamera());
        assertEquals(TODAY, quote.getCheckIn());
        assertEquals(TODAY.plusDays(2), quote.getCheckOut());
        // clock fixed at 20/11/2026 ore 10:00 (Europe/Rome)
        assertEquals(LocalDateTime.of(2026, 11, 20, 10, 0), quote.getCalcolatoIl());
        assertTrue(quote.toString().contains("camera 101"));
        assertTrue(quote.toString().contains("260.00") || quote.toString().contains("160.00"));
    }

    // ------------------------------------------------------------------
    // FR-12 - Strumento di verifica della tariffa
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-12: la riga della notte mostra tariffa base, stagione applicata e prezzo finale")
    void rateRowShowsBaseSeasonAndFinalRate() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", TODAY, TODAY, 1.25));

        Preventivo quote = pricing.quote(room, TODAY, TODAY.plusDays(2));
        String rigaInStagione = quote.getRighe().get(0).toString();
        String rigaFuoriStagione = quote.getRighe().get(1).toString();

        assertTrue(rigaInStagione.contains("base 80.00"), rigaInStagione);
        assertTrue(rigaInStagione.contains("Autunno"), rigaInStagione);
        assertTrue(rigaInStagione.contains("x1.25"), rigaInStagione);
        assertTrue(rigaInStagione.contains("100.00"), rigaInStagione);
        assertTrue(rigaFuoriStagione.contains("nessuna stagione"), rigaFuoriStagione);
        assertTrue(rigaFuoriStagione.contains("80.00"), rigaFuoriStagione);
    }

    // ------------------------------------------------------------------
    // Validazione
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Il preventivo rifiuta intervalli invalidi o camera mancante")
    void quoteRejectsInvalidInput() {
        assertThrows(ValidationException.class, () -> pricing.quote(null, TODAY, TODAY.plusDays(1)));
        assertThrows(ValidationException.class, () -> pricing.quote(room, TODAY.plusDays(2), TODAY));
        assertThrows(ValidationException.class, () -> pricing.quote(room, TODAY, TODAY));
        assertThrows(ValidationException.class, () -> pricing.quote(room, null, TODAY.plusDays(1)));
        assertThrows(ValidationException.class, () -> pricing.quote(room, TODAY, null));
        assertThrows(ValidationException.class,
                () -> new PrezzaturaAdapter(new PricingService(), null));
    }

    // ------------------------------------------------------------------
    // Adapter
    // ------------------------------------------------------------------

    @Test
    @DisplayName("L'adapter delega al motore esistente e lo espone come adaptee")
    void adapterDelegatesToThePricingService() {
        SeasonDao.getInstance().insert(new Stagione("Autunno", TODAY, TODAY.plusDays(5), 1.25));
        PrezzaturaAdapter adapter = (PrezzaturaAdapter) pricing;

        assertSame(engine, adapter.getAdaptee());
        assertEquals(0, engine.nightlyRate(room, TODAY)
                .compareTo(adapter.nightlyRate(room, TODAY)));
        assertEquals(0, engine.stayTotal(room, TODAY, TODAY.plusDays(3))
                .compareTo(adapter.stayTotal(room, TODAY, TODAY.plusDays(3))));
        // the quote total is exactly what the adapted engine computes
        assertEquals(0, engine.stayTotal(room, TODAY, TODAY.plusDays(3))
                .compareTo(adapter.quote(room, TODAY, TODAY.plusDays(3)).getTotale()));
    }

    // ------------------------------------------------------------------

    private Camera roomByNumber(String number) {
        return RoomDao.getInstance().findAll().stream()
                .filter(r -> number.equals(r.getNumero()))
                .findFirst()
                .orElseThrow();
    }
}
