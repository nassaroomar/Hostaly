package daoTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dao.RoomDao;
import database.DatabaseException;
import databaseTest.TestDatabase;
import enums.StatoCamera;
import enums.TipologiaCamera;
import model.Camera;

class RoomDaoTest {

    private RoomDao dao;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        dao = RoomDao.getInstance();
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    void insertAndFindKeepsAllFields() {
        Camera room = new Camera("301", 3, TipologiaCamera.SUITE, new BigDecimal("250.50"), 2, StatoCamera.AVAILABLE, "Vista mare");
        long id = dao.insert(room);

        Camera found = dao.findById(id).orElseThrow();
        assertEquals("301", found.getNumero());
        assertEquals(3, found.getPiano());
        assertEquals(TipologiaCamera.SUITE, found.getTipologia());
        assertEquals(0, new BigDecimal("250.50").compareTo(found.getPrezzoBase()));
        assertEquals(2, found.getMaxOspiti());
        assertEquals(StatoCamera.AVAILABLE, found.getStato());
        assertEquals("Vista mare", found.getNota());
    }

    @Test
    void roomNumberMustBeUnique() {
        dao.insert(new Camera("101", 1, TipologiaCamera.SINGLE, new BigDecimal("80"), 1, StatoCamera.AVAILABLE, null));
        assertThrows(DatabaseException.class, () ->
                dao.insert(new Camera("101", 1, TipologiaCamera.DOUBLE, new BigDecimal("100"), 2, StatoCamera.AVAILABLE, null)));
    }

    @Test
    void findAllReturnsRoomsOrderedByNumber() {
        dao.insert(new Camera("202", 2, TipologiaCamera.DOUBLE, new BigDecimal("120"), 2, StatoCamera.AVAILABLE, null));
        dao.insert(new Camera("101", 1, TipologiaCamera.SINGLE, new BigDecimal("80"), 1, StatoCamera.AVAILABLE, null));
        assertEquals("101", dao.findAll().get(0).getNumero());
        assertEquals(2, dao.findAll().size());
    }

    @Test
    void updateChangesStatusAndPrice() {
        Camera room = new Camera("102", 1, TipologiaCamera.DOUBLE, new BigDecimal("110"), 2, StatoCamera.AVAILABLE, null);
        dao.insert(room);

        room.setStato(StatoCamera.TO_CLEAN);
        room.setPrezzoBase(new BigDecimal("125.00"));
        dao.update(room);

        Camera reloaded = dao.findById(room.getId()).orElseThrow();
        assertEquals(StatoCamera.TO_CLEAN, reloaded.getStato());
        assertEquals(0, new BigDecimal("125.00").compareTo(reloaded.getPrezzoBase()));
    }

    @Test
    void deleteRemovesRoom() {
        Camera room = new Camera("103", 1, TipologiaCamera.DOUBLE, new BigDecimal("110"), 2, StatoCamera.AVAILABLE, null);
        long id = dao.insert(room);

        assertTrue(dao.delete(id));
        assertFalse(dao.findById(id).isPresent());
    }
}
