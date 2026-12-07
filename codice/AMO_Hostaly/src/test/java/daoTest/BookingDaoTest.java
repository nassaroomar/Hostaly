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
import dao.RoomDao;
import dao.UserDao;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;
import model.Camera;
import model.Cliente;
import model.Prenotazione;

class BookingDaoTest {

    private BookingDao dao;
    private long guestId;
    private long roomId;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        dao = BookingDao.getInstance();
        guestId = UserDao.getInstance().insert(new Cliente("mario", "hash", "Mario Rossi", null));
        roomId = RoomDao.getInstance().insert(
                new Camera("101", 1, TipologiaCamera.SINGLE, new BigDecimal("80"), 1, StatoCamera.AVAILABLE, null));
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    void insertAndFindKeepsDatesAndStatus() {
        Prenotazione booking = newBooking(LocalDate.of(2027, 6, 10), LocalDate.of(2027, 6, 12));
        long id = dao.insert(booking);

        Prenotazione found = dao.findById(id).orElseThrow();
        assertEquals(LocalDate.of(2027, 6, 10), found.getCheckIn());
        assertEquals(LocalDate.of(2027, 6, 12), found.getCheckOut());
        assertEquals(StatoPrenotazione.PENDING, found.getStato());
        assertEquals(guestId, found.getIdCliente());
        assertEquals(roomId, found.getIdCamera());
        assertNull(found.getDataConferma());
    }

    @Test
    void updateStoresConfirmationAndCancellationData() {
        Prenotazione booking = newBooking(LocalDate.of(2027, 7, 1), LocalDate.of(2027, 7, 3));
        dao.insert(booking);

        booking.setStato(StatoPrenotazione.CANCELLED);
        booking.setDataAnnullamento(LocalDateTime.of(2027, 6, 20, 9, 30));
        booking.setAnnullataDa("CLIENT");
        booking.setPenale(new BigDecimal("80"));
        dao.update(booking);

        Prenotazione reloaded = dao.findById(booking.getId()).orElseThrow();
        assertEquals(StatoPrenotazione.CANCELLED, reloaded.getStato());
        assertEquals(LocalDateTime.of(2027, 6, 20, 9, 30), reloaded.getDataAnnullamento());
        assertEquals("CLIENT", reloaded.getAnnullataDa());
        assertEquals(0, new BigDecimal("80").compareTo(reloaded.getPenale()));
    }

    @Test
    void findByGuestIdReturnsOnlyOwnBookings() {
        dao.insert(newBooking(LocalDate.of(2027, 8, 1), LocalDate.of(2027, 8, 2)));
        dao.insert(newBooking(LocalDate.of(2027, 8, 5), LocalDate.of(2027, 8, 6)));
        long otherGuest = UserDao.getInstance().insert(new Cliente("luca", "hash", "Luca", null));
        dao.insert(new Prenotazione(otherGuest, "Luca", roomId, LocalDate.of(2027, 9, 1), LocalDate.of(2027, 9, 2),
                StatoPrenotazione.PENDING, LocalDateTime.of(2026, 11, 23, 10, 0), null));

        assertEquals(2, dao.findByGuestId(guestId).size());
        assertEquals(3, dao.findAll().size());
    }

    @Test
    void deleteRemovesBooking() {
        Prenotazione booking = newBooking(LocalDate.of(2027, 10, 1), LocalDate.of(2027, 10, 2));
        long id = dao.insert(booking);

        assertTrue(dao.delete(id));
        assertFalse(dao.findById(id).isPresent());
    }

    private Prenotazione newBooking(LocalDate checkIn, LocalDate checkOut) {
        return new Prenotazione(guestId, "Mario Rossi", roomId, checkIn, checkOut,
                StatoPrenotazione.PENDING, LocalDateTime.of(2026, 11, 23, 10, 0), null);
    }
}
