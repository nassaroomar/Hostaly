package daoTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dao.ServiceDao;
import databaseTest.TestDatabase;
import enums.CategoriaServizio;
import model.ServizioExtra;

class ServiceDaoTest {

    private ServiceDao dao;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        dao = ServiceDao.getInstance();
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    void insertAndFindKeepsCategoryAndPrice() {
        ServizioExtra service = new ServizioExtra("Minibar", CategoriaServizio.MINIBAR, new BigDecimal("8.00"), "Consumazioni");
        long id = dao.insert(service);

        ServizioExtra found = dao.findById(id).orElseThrow();
        assertEquals("Minibar", found.getNome());
        assertEquals(CategoriaServizio.MINIBAR, found.getCategoria());
        assertEquals(0, new BigDecimal("8.00").compareTo(found.getPrezzo()));
        assertTrue(found.isAttivo());
    }

    @Test
    void updateCanSuspendService() {
        ServizioExtra service = new ServizioExtra("Spa", CategoriaServizio.SPA, new BigDecimal("60"), "Ingresso");
        dao.insert(service);

        service.setAttivo(false);
        service.setPrezzo(new BigDecimal("65"));
        dao.update(service);

        ServizioExtra reloaded = dao.findById(service.getId()).orElseThrow();
        assertFalse(reloaded.isAttivo());
        assertEquals(0, new BigDecimal("65").compareTo(reloaded.getPrezzo()));
    }

    @Test
    void findAllReturnsAllServices() {
        dao.insert(new ServizioExtra("Colazione", CategoriaServizio.BREAKFAST, new BigDecimal("12"), null));
        dao.insert(new ServizioExtra("Parcheggio", CategoriaServizio.PARKING, new BigDecimal("10"), null));
        assertEquals(2, dao.findAll().size());
    }

    @Test
    void deleteRemovesService() {
        long id = dao.insert(new ServizioExtra("Lavanderia", CategoriaServizio.LAUNDRY, new BigDecimal("15"), null));
        assertTrue(dao.delete(id));
        assertFalse(dao.findById(id).isPresent());
    }
}
