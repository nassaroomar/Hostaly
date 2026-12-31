package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.UserDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.Ruolo;
import model.Utenti;
import service.AuthService;
import service.AuthorizationException;
import service.Sessione;
import service.ValidationException;

/**
 * Modification of staff accounts (SRS FR-05): name, role and optional
 * password reset, reserved to the ADMIN.
 */
class StaffUpdateTest {

    private AuthService auth;
    private Sessione admin;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        auth = new AuthService();
        admin = auth.login("admin", "admin123");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    @DisplayName("FR-05: l'Admin modifica nome, ruolo e password di un account staff")
    void adminUpdatesStaffAccount() {
        Utenti created = auth.createStaff(admin, "luca", "luca1234", "Luca Verdi", Ruolo.GESTORE);
        Sessione lucaSession = auth.login("luca", "luca1234");

        Utenti updated = auth.updateStaff(admin, created.getId(), "Luca Bianchi",
                Ruolo.ADMIN, "nuova1234");

        assertEquals("Luca Bianchi", updated.getFullName());
        assertEquals(Ruolo.ADMIN, updated.getRole());
        Utenti stored = UserDao.getInstance().findById(created.getId()).orElseThrow();
        assertEquals("Luca Bianchi", stored.getFullName());
        assertEquals(Ruolo.ADMIN, stored.getRole());
        assertFalse(lucaSession.isValid());
        assertNotNull(auth.login("luca", "nuova1234"));
        assertNotNull(auth.findByUsername("luca"));
    }

    @Test
    @DisplayName("FR-05: password vuota mantiene quella esistente")
    void blankPasswordKeepsCurrentOne() {
        Utenti created = auth.createStaff(admin, "anna", "anna1234", "Anna Neri", Ruolo.GESTORE);

        auth.updateStaff(admin, created.getId(), "Anna Bianchi", Ruolo.GESTORE, "  ");

        assertEquals("Anna Bianchi", UserDao.getInstance().findById(created.getId()).orElseThrow().getFullName());
        assertNotNull(auth.login("anna", "anna1234"));
    }

    @Test
    @DisplayName("FR-05: modifica staff solo Admin e con dati validi")
    void staffUpdateIsAdminOnlyAndValidated() {
        Utenti created = auth.createStaff(admin, "paolo", "paolo123", "Paolo Blu", Ruolo.GESTORE);
        Sessione gestore = auth.login("gestore", "gestore123");

        assertThrows(AuthorizationException.class, () -> auth.updateStaff(gestore, created.getId(),
                "Paolo Rossi", Ruolo.ADMIN, null));
        assertThrows(ValidationException.class, () -> auth.updateStaff(admin, created.getId(),
                "Paolo Rossi", Ruolo.CLIENTE, null));
        assertThrows(ValidationException.class, () -> auth.updateStaff(admin, created.getId(),
                "   ", Ruolo.GESTORE, null));
        assertThrows(ValidationException.class, () -> auth.updateStaff(admin, created.getId(),
                "Paolo Rossi", Ruolo.GESTORE, "123"));
        assertThrows(ValidationException.class, () -> auth.updateStaff(admin,
                admin.getUser().getId(), "Admin Hotel", Ruolo.GESTORE, null));
        assertThrows(ValidationException.class, () -> auth.updateStaff(admin,
                999999L, "Nessuno", Ruolo.GESTORE, null));
    }

    @Test
    @DisplayName("FR-05: un account staff puo' essere disattivato e riattivato")
    void staffCanBeDeactivatedAndReactivated() {
        Utenti created = auth.createStaff(admin, "sara", "sara1234", "Sara Viola", Ruolo.GESTORE);

        auth.setActive(admin, created.getId(), false);
        assertFalse(UserDao.getInstance().findById(created.getId()).orElseThrow().isActive());
        assertThrows(AuthorizationException.class, () -> auth.login("sara", "sara1234"));

        auth.setActive(admin, created.getId(), true);
        assertTrue(UserDao.getInstance().findById(created.getId()).orElseThrow().isActive());
        assertNotNull(auth.login("sara", "sara1234"));
    }
}
