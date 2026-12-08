package daoTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dao.BookingDao;
import dao.InvoiceDao;
import dao.RoomDao;
import dao.UserDao;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.StatoFatura;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;
import model.Camera;
import model.Cliente;
import model.Fattura;
import model.Prenotazione;

class InvoiceDaoTest {

    private InvoiceDao dao;
    private long guestId;
    private long bookingId;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        dao = InvoiceDao.getInstance();
        guestId = UserDao.getInstance().insert(new Cliente("mario", "hash", "Mario Rossi", null));
        long roomId = RoomDao.getInstance().insert(
                new Camera("101", 1, TipologiaCamera.SINGLE, new BigDecimal("80"), 1, StatoCamera.AVAILABLE, null));
        bookingId = BookingDao.getInstance().insert(new Prenotazione(guestId, "Mario Rossi", roomId,
                LocalDate.of(2027, 6, 10), LocalDate.of(2027, 6, 12), StatoPrenotazione.CHECKED_OUT,
                LocalDateTime.of(2026, 11, 23, 10, 0), null));
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    void insertAndFindKeepsTotalsAndStatus() {
        Fattura invoice = newInvoice(new BigDecimal("160.00"));
        long id = dao.insert(invoice);

        Fattura found = dao.findById(id).orElseThrow();
        assertEquals(bookingId, found.getIdPrenotazione());
        assertEquals(0, new BigDecimal("160.00").compareTo(found.getTotale()));
        assertEquals(StatoFatura.ISSUED, found.getStato());
        assertEquals(LocalDate.of(2027, 6, 10), found.getCheckIn());
        assertNull(found.getDataPagamento());
    }

    @Test
    void updateRegistersPayment() {
        Fattura invoice = newInvoice(new BigDecimal("160.00"));
        dao.insert(invoice);

        invoice.setStato(StatoFatura.PAID);
        invoice.setDataPagamento(LocalDateTime.of(2027, 6, 12, 11, 0));
        dao.update(invoice);

        Fattura reloaded = dao.findById(invoice.getId()).orElseThrow();
        assertEquals(StatoFatura.PAID, reloaded.getStato());
        assertEquals(LocalDateTime.of(2027, 6, 12, 11, 0), reloaded.getDataPagamento());
    }

    @Test
    void findByGuestIdReturnsOnlyThatGuestInvoices() {
        dao.insert(newInvoice(new BigDecimal("100.00")));
        long otherGuest = UserDao.getInstance().insert(new Cliente("luca", "hash", "Luca", null));
        dao.insert(new Fattura(bookingId, otherGuest, "Luca", "101", LocalDate.of(2027, 6, 10),
                LocalDate.of(2027, 6, 12), LocalDateTime.of(2027, 6, 12, 10, 0), BigDecimal.ZERO,
                BigDecimal.ZERO, new BigDecimal("50.00"), StatoFatura.ISSUED));

        assertEquals(1, dao.findByGuestId(guestId).size());
        assertEquals(2, dao.findAll().size());
    }

    @Test
    void deleteRemovesInvoice() {
        Fattura invoice = newInvoice(new BigDecimal("90.00"));
        long id = dao.insert(invoice);

        assertTrue(dao.delete(id));
        assertFalse(dao.findById(id).isPresent());
    }

    private Fattura newInvoice(BigDecimal total) {
        return new Fattura(bookingId, guestId, "Mario Rossi", "101", LocalDate.of(2027, 6, 10),
                LocalDate.of(2027, 6, 12), LocalDateTime.of(2027, 6, 12, 10, 0), BigDecimal.ZERO,
                BigDecimal.ZERO, total, StatoFatura.ISSUED);
    }
}
