package serviceTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dao.UserDao;
import database.PopolaDatabase;
import databaseTest.TestDatabase;
import enums.Ruolo;
import model.Utenti;
import service.AccessControl;
import service.AuthorizationException;
import service.AuthService;
import service.ConflictException;
import service.SessionManager;
import service.Sessione;
import service.ValidationException;

/**
 * Autenticazione, sessione e controllo accessi per ruolo
 * (SRS FR-01 .. FR-05).
 */
class AuthServiceTest {

    private AuthService auth;
    private AccessControl access;

    @BeforeEach
    void setUp() {
        TestDatabase.useInMemoryDatabase();
        PopolaDatabase.populateIfEmpty();
        auth = new AuthService();
        access = auth.access();
    }

    @AfterEach
    void tearDown() {
        TestDatabase.reset();
    }

    // ------------------------------------------------------------------
    // FR-01 - Login
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-01: login riuscito con credenziali corrette e route del ruolo")
    void loginWithValidCredentials() {
        Sessione session = auth.login("mario", "mario123");

        assertNotNull(session);
        assertEquals("mario", session.getUser().getUsername());
        assertEquals(Ruolo.CLIENTE, session.getUser().getRole());
        assertEquals("/client", AccessControl.homeRoute(session.getUser().getRole()));
    }

    @Test
    @DisplayName("FR-01: ogni ruolo viene reindirizzato alla propria route")
    void eachRoleRedirectsToItsOwnRoute() {
        assertEquals("/admin", AccessControl.homeRoute(auth.login("admin", "admin123").getUser().getRole()));
        assertEquals("/gestore", AccessControl.homeRoute(auth.login("gestore", "gestore123").getUser().getRole()));
        assertEquals("/client", AccessControl.homeRoute(auth.login("mario", "mario123").getUser().getRole()));
    }

    @Test
    @DisplayName("FR-01: login case-insensitive sullo username")
    void loginIsCaseInsensitiveOnUsername() {
        Sessione session = auth.login("MARIO", "mario123");
        assertEquals("mario", session.getUser().getUsername());
    }

    @Test
    @DisplayName("FR-01: password errata -> credenziali errate + evento LOGIN_FAILED")
    void wrongPasswordIsRejected() {
        AuthorizationException ex = assertThrows(AuthorizationException.class,
                () -> auth.login("mario", "sbagliata"));
        assertEquals("Credenziali errate", ex.getMessage());
    }

    @Test
    @DisplayName("FR-01: username inesistente -> credenziali errate")
    void unknownUserIsRejected() {
        assertThrows(AuthorizationException.class, () -> auth.login("nessuno", "mario123"));
    }

    @Test
    @DisplayName("FR-01: campi vuoti rifiutati")
    void blankCredentialsAreRejected() {
        assertThrows(AuthorizationException.class, () -> auth.login("", ""));
        assertThrows(AuthorizationException.class, () -> auth.login("mario", ""));
        assertThrows(AuthorizationException.class, () -> auth.login(null, null));
    }

    @Test
    @DisplayName("FR-01: un account disattivato non puo' fare login")
    void inactiveUserCannotLogin() {
        Utenti mario = auth.findByUsername("mario");
        auth.setActive(adminSession(), mario.getId(), false);

        AuthorizationException ex = assertThrows(AuthorizationException.class,
                () -> auth.login("mario", "mario123"));
        assertTrue(ex.getMessage().contains("disattivato"));
    }

    // ------------------------------------------------------------------
    // FR-03 - Logout / sessione
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-03: il logout invalida la sessione")
    void logoutInvalidatesSession() {
        Sessione session = auth.login("mario", "mario123");
        String token = session.getToken();
        assertTrue(auth.sessions().find(token).isPresent());

        auth.logout(session);

        assertFalse(auth.sessions().find(token).isPresent());
        assertFalse(session.isValid());
        assertEquals(0, auth.sessions().activeCount());
    }

    @Test
    @DisplayName("FR-03: dopo il logout le route protette tornano alla pagina di login")
    void protectedRouteRedirectsToLoginAfterLogout() {
        Sessione session = auth.login("mario", "mario123");
        assertTrue(access.canAccess(session, "/client"));
        assertNull(access.redirectFor(session, "/client"));

        auth.logout(session);

        assertFalse(access.canAccess(session, "/client"));
        assertEquals(AccessControl.LOGIN_ROUTE, access.redirectFor(session, "/client"));
    }

    @Test
    @DisplayName("FR-03: una sessione scaduta non e' piu' valida")
    void expiredSessionIsRejected() {
        MutableClock clock = new MutableClock();
        SessionManager manager = new SessionManager(clock);
        AuthService service = new AuthService(manager, access);

        Sessione session = service.login("mario", "mario123");
        assertTrue(manager.find(session.getToken()).isPresent());

        clock.advance(SessionManager.TIMEOUT.plusMinutes(1));

        assertFalse(manager.find(session.getToken()).isPresent());
        assertFalse(session.isValid());
        assertEquals(AccessControl.LOGIN_ROUTE, access.redirectFor(session, "/client"));
    }

    @Test
    @DisplayName("FR-03: la sessione viene rinnovata ad ogni accesso valido")
    void sessionIsExtendedOnAccess() {
        MutableClock clock = new MutableClock();
        SessionManager manager = new SessionManager(clock);
        AuthService service = new AuthService(manager, access);

        Sessione session = service.login("mario", "mario123");
        clock.advance(Duration.ofMinutes(10));
        Sessione found = manager.find(session.getToken()).orElseThrow();
        found.extend(clock.instant().plus(SessionManager.TIMEOUT));

        clock.advance(Duration.ofMinutes(20));
        assertTrue(manager.find(session.getToken()).isPresent());
        assertTrue(access.canAccess(found, "/client"));
    }

    // ------------------------------------------------------------------
    // FR-02 - Registrazione
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-02: registrazione cliente con account attivo utilizzabile subito")
    void registerClienteCreatesUsableAccount() {
        Utenti created = auth.registerCliente("luca", "password1", "Luca Bianchi", "luca@hostaly.it");

        assertEquals(Ruolo.CLIENTE, created.getRole());
        assertTrue(created.isActive());
        assertNotNull(created.getId());
        Sessione session = auth.login("luca", "password1");
        assertEquals(Ruolo.CLIENTE, session.getUser().getRole());
    }

    @Test
    @DisplayName("FR-02: username gia' in uso -> errore esplicito")
    void duplicateUsernameIsRejected() {
        assertThrows(ConflictException.class,
                () -> auth.registerCliente("mario", "password1", "Altro Mario", "a@b.it"));
        assertThrows(ConflictException.class,
                () -> auth.registerCliente("MARIO", "password1", "Altro Mario", "a@b.it"));
    }

    @Test
    @DisplayName("FR-02: validazione dei dati di registrazione")
    void registrationValidation() {
        assertThrows(ValidationException.class,
                () -> auth.registerCliente("ab", "password1", "Nome", "a@b.it"));
        assertThrows(ValidationException.class,
                () -> auth.registerCliente("nuovo", "123", "Nome", "a@b.it"));
        assertThrows(ValidationException.class,
                () -> auth.registerCliente("nuovo", "password1", "  ", "a@b.it"));
        assertThrows(ValidationException.class,
                () -> auth.registerCliente(null, "password1", "Nome", "a@b.it"));
    }

    // ------------------------------------------------------------------
    // FR-04 - Blocco delle route per ruolo
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-04: un utente autenticato accede solo alla propria route")
    void userAccessesOnlyItsOwnRoute() {
        Sessione mario = auth.login("mario", "mario123");

        assertTrue(access.canAccess(mario, "/client"));
        assertFalse(access.canAccess(mario, "/admin"));
        assertFalse(access.canAccess(mario, "/gestore"));
        assertEquals("/client", access.redirectFor(mario, "/admin"));
        assertEquals("/client", access.redirectFor(mario, "/gestore"));
        assertNull(access.redirectFor(mario, "/client"));
    }

    @Test
    @DisplayName("FR-04: un visitatore non autenticato viene bloccato su ogni route protetta")
    void unauthenticatedUserIsBlockedOnProtectedRoutes() {
        assertFalse(access.canAccess(null, "/admin"));
        assertFalse(access.canAccess(null, "/gestore"));
        assertFalse(access.canAccess(null, "/client"));
        assertEquals(AccessControl.LOGIN_ROUTE, access.redirectFor(null, "/admin"));
        assertThrows(AuthorizationException.class, () -> access.requireAdmin(null));
    }

    @Test
    @DisplayName("FR-04: il Gestore non puo' accedere alla route Admin")
    void gestoreCannotAccessAdminRoute() {
        Sessione gestore = auth.login("gestore", "gestore123");

        assertFalse(access.canAccess(gestore, "/admin"));
        assertEquals("/gestore", access.redirectFor(gestore, "/admin"));
        assertTrue(access.canAccess(gestore, "/gestore"));
        assertThrows(AuthorizationException.class, () -> access.requireAdmin(gestore));
    }

    @Test
    @DisplayName("FR-04: l'Admin non puo' accedere alla route del Cliente")
    void adminCannotAccessClientRoute() {
        Sessione admin = auth.login("admin", "admin123");

        assertFalse(access.canAccess(admin, "/client"));
        assertEquals("/admin", access.redirectFor(admin, "/client"));
    }

    @Test
    @DisplayName("FR-04: la pagina di login e' sempre raggiungibile")
    void loginRouteIsAlwaysPublic() {
        assertNull(access.requiredRole(AccessControl.LOGIN_ROUTE));
        assertTrue(access.canAccess(null, AccessControl.LOGIN_ROUTE));
        assertTrue(access.canAccess(auth.login("mario", "mario123"), AccessControl.LOGIN_ROUTE));
    }

    @Test
    @DisplayName("FR-04: un account disattivato perde l'accesso alle route protette")
    void inactiveUserLosesRouteAccess() {
        Sessione mario = auth.login("mario", "mario123");
        assertTrue(access.canAccess(mario, "/client"));

        auth.setActive(adminSession(), mario.getUser().getId(), false);

        assertFalse(access.canAccess(mario, "/client"));
        assertEquals(AccessControl.LOGIN_ROUTE, access.redirectFor(mario, "/client"));
        assertThrows(AuthorizationException.class, () -> access.requireAuthenticated(mario));
    }

    // ------------------------------------------------------------------
    // FR-05 - Gestione account (solo ADMIN)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("FR-05: solo l'Admin crea gli account di staff")
    void onlyAdminCreatesStaffAccounts() {
        assertThrows(AuthorizationException.class, () -> auth.createStaff(
                auth.login("gestore", "gestore123"), "paolo", "password1", "Paolo Verdi", Ruolo.GESTORE));

        Utenti created = auth.createStaff(adminSession(), "paolo", "password1", "Paolo Verdi", Ruolo.GESTORE);

        assertNotNull(created);
        assertEquals(Ruolo.GESTORE, created.getRole());
        assertTrue(created.isActive());
        assertNotNull(auth.login("paolo", "password1"));
    }

    @Test
    @DisplayName("FR-05: un account staff non puo' avere ruolo CLIENTE")
    void staffCannotBeCreatedAsClient() {
        assertThrows(ValidationException.class, () -> auth.createStaff(
                adminSession(), "paolo", "password1", "Paolo Verdi", Ruolo.CLIENTE));
    }

    @Test
    @DisplayName("FR-05: username staff duplicato rifiutato")
    void duplicateStaffUsernameIsRejected() {
        assertThrows(ConflictException.class, () -> auth.createStaff(
                adminSession(), "gestore", "password1", "Clone", Ruolo.GESTORE));
    }

    @Test
    @DisplayName("FR-05: attivazione/disattivazione solo Admin e mai sul proprio account")
    void accountStateRules() {
        Utenti mario = auth.findByUsername("mario");
        Sessione gestore = auth.login("gestore", "gestore123");

        assertThrows(AuthorizationException.class,
                () -> auth.setActive(gestore, mario.getId(), false));
        assertThrows(ValidationException.class,
                () -> auth.setActive(adminSession(), adminSession().getUser().getId(), false));

        auth.setActive(adminSession(), mario.getId(), false);
        assertFalse(UserDao.getInstance().findById(mario.getId()).orElseThrow().isActive());

        auth.setActive(adminSession(), mario.getId(), true);
        assertTrue(UserDao.getInstance().findById(mario.getId()).orElseThrow().isActive());
        assertNotNull(auth.login("mario", "mario123"));
    }

    @Test
    @DisplayName("FR-05: disattivare un account ne elimina le sessioni attive")
    void deactivatingAccountKillsItsSessions() {
        Sessione mario = auth.login("mario", "mario123");
        assertEquals(1, auth.sessions().activeCount());

        auth.setActive(adminSession(), mario.getUser().getId(), false);

        assertEquals(1, auth.sessions().activeCount()); // only the admin's
        assertFalse(auth.sessions().find(mario.getToken()).isPresent());
        assertFalse(mario.isValid());
    }

    @Test
    @DisplayName("FR-05: l'elenco staff contiene Admin e Gestore ma non i clienti")
    void staffListingExcludesClients() {
        assertEquals(2, auth.listStaff().size());
        assertEquals(1, auth.listClienti().size());
        assertTrue(auth.listStaff().stream().allMatch(u ->
                u.getRole() == Ruolo.ADMIN || u.getRole() == Ruolo.GESTORE));
    }

    // ------------------------------------------------------------------

    private Sessione adminSession() {
        return auth.login("admin", "admin123");
    }

    /** Test clock that can be advanced to simulate session expiry. */
    private static final class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-01-01T10:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
