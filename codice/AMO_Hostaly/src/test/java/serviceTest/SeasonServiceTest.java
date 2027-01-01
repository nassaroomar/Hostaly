package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import database.PopolaDatabase;
import databaseTest.TestDatabase;
import model.Stagione;
import service.AuthService;
import service.AuthorizationException;
import service.SeasonService;
import service.Sessione;
import service.ValidationException;

/**
 * Seasonal pricing periods (SRS FR-11): CRUD reserved to the ADMIN with
 * validation of the date window and of the multiplier.
 */
class SeasonServiceTest {

    private AuthService auth;
    private SeasonService seasons;
    private Sessione admin;
    private Sessione gestore;
    private Sessione mario;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        auth = new AuthService();
        seasons = new SeasonService(auth.access());
        admin = auth.login("admin", "admin123");
        gestore = auth.login("gestore", "gestore123");
        mario = auth.login("mario", "mario123");
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    @Test
    @DisplayName("FR-11: l'Admin crea, modifica ed elimina una stagione con fattore")
    void adminManagesSeasons() {
        Stagione created = seasons.add(admin, "Primavera 2030",
                LocalDate.of(2030, 3, 1), LocalDate.of(2030, 5, 31), 1.15);
        assertEquals("Primavera 2030", created.getNome());
        assertEquals(1.15, created.getMoltiplicatore());
        assertTrue(seasons.findAll().stream().anyMatch(s -> s.getNome().equals("Primavera 2030")));

        Stagione updated = seasons.update(admin, created.getId(), "Estate 2030",
                LocalDate.of(2030, 6, 1), LocalDate.of(2030, 8, 31), 1.40);
        assertEquals("Estate 2030", updated.getNome());
        assertEquals(1.40, seasons.get(created.getId()).getMoltiplicatore());

        seasons.delete(admin, created.getId());
        assertFalse(seasons.findAll().stream().anyMatch(s -> s.getId().equals(created.getId())));
    }

    @Test
    @DisplayName("FR-11: solo l'Admin gestisce le stagioni")
    void seasonManagementIsAdminOnly() {
        assertThrows(AuthorizationException.class, () -> seasons.add(gestore, "Test",
                LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2), 1.0));
        assertThrows(AuthorizationException.class, () -> seasons.add(mario, "Test",
                LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2), 1.0));

        Stagione existing = seasons.findAll().get(0);
        assertThrows(AuthorizationException.class, () -> seasons.update(gestore, existing.getId(),
                "Modificata", LocalDate.of(2030, 1, 1), LocalDate.of(2030, 1, 2), 1.0));
        assertThrows(AuthorizationException.class, () -> seasons.delete(mario, existing.getId()));
    }

    @Test
    @DisplayName("FR-11: nome, date e fattore vengono validati")
    void seasonDataIsValidated() {
        LocalDate start = LocalDate.of(2030, 6, 1);
        LocalDate end = LocalDate.of(2030, 8, 31);

        assertThrows(ValidationException.class,
                () -> seasons.add(admin, "  ", start, end, 1.2));
        assertThrows(ValidationException.class,
                () -> seasons.add(admin, "Senza date", null, end, 1.2));
        assertThrows(ValidationException.class,
                () -> seasons.add(admin, "Senza fine", start, null, 1.2));
        assertThrows(ValidationException.class,
                () -> seasons.add(admin, "Date invertite", end, start, 1.2));
        assertThrows(ValidationException.class,
                () -> seasons.add(admin, "Fattore zero", start, end, 0));
        assertThrows(ValidationException.class,
                () -> seasons.add(admin, "Fattore negativo", start, end, -0.5));
        assertThrows(ValidationException.class,
                () -> seasons.get(999999L));
    }
}
