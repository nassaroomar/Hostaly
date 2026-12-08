package daoTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dao.SeasonDao;
import databaseTest.TestDatabase;
import model.Stagione;

class SeasonDaoTest {

    private SeasonDao dao;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        dao = SeasonDao.getInstance();
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    void insertAndFindKeepsDatesAndFactor() {
        Stagione season = new Stagione("Alta stagione", LocalDate.of(2027, 6, 1), LocalDate.of(2027, 8, 31), 1.30);
        long id = dao.insert(season);

        Stagione found = dao.findById(id).orElseThrow();
        assertEquals("Alta stagione", found.getNome());
        assertEquals(LocalDate.of(2027, 6, 1), found.getDataInizio());
        assertEquals(LocalDate.of(2027, 8, 31), found.getDataFine());
        assertEquals(1.30, found.getMoltiplicatore());
    }

    @Test
    void findAllOrdersByStartDate() {
        dao.insert(new Stagione("Estate", LocalDate.of(2027, 6, 1), LocalDate.of(2027, 8, 31), 1.30));
        dao.insert(new Stagione("Inverno", LocalDate.of(2027, 1, 7), LocalDate.of(2027, 3, 31), 0.85));
        assertEquals("Inverno", dao.findAll().get(0).getNome());
    }

    @Test
    void updateChangesFactor() {
        Stagione season = new Stagione("Natale", LocalDate.of(2027, 12, 20), LocalDate.of(2028, 1, 6), 1.20);
        dao.insert(season);

        season.setMoltiplicatore(1.50);
        dao.update(season);

        assertEquals(1.50, dao.findById(season.getId()).orElseThrow().getMoltiplicatore());
    }

    @Test
    void deleteRemovesSeason() {
        Stagione season = new Stagione("Temp", LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 2), 1.00);
        long id = dao.insert(season);

        assertTrue(dao.delete(id));
        assertFalse(dao.findById(id).isPresent());
    }
}
