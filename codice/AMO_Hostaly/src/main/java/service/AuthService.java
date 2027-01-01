package service;

import java.util.List;
import java.util.Locale;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import dao.UserDao;
import enums.Ruolo;
import model.Admin;
import model.Cliente;
import model.Gestore;
import model.Utenti;
import util.PasswordHasher;

/**
 * Authentication and account management (SRS FR-01 .. FR-05).
 *
 * Rules:
 *  - username is case-insensitive and cannot be duplicated;
 *  - failed login for wrong password / inactive account (event LOGIN_FAILED);
 *  - only the ADMIN can create staff accounts (GESTORE / ADMIN) or
 *    activate / deactivate existing accounts.
 */
public class AuthService {

    private static final Logger LOGGER = LogManager.getLogger(AuthService.class);

    private final UserDao users = UserDao.getInstance();
    private final SessionManager sessions;
    private final AccessControl access;

    public AuthService() {
        this(new SessionManager(), new AccessControl());
    }

    public AuthService(SessionManager sessions, AccessControl access) {
        this.sessions = sessions;
        this.access = access;
    }

    public SessionManager sessions() {
        return sessions;
    }

    public AccessControl access() {
        return access;
    }

    // ------------------------------------------------------------------
    // Authentication (FR-01, FR-03)
    // ------------------------------------------------------------------

    /**
     * Logs in with username and password and opens a session.
     *
     * @return the new session
     * @throws AuthorizationException when credentials are wrong or the account
     *                               is inactive (event LOGIN_FAILED)
     */
    public Sessione login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            LOGGER.warn("event=LOGIN_FAILED reason=blank_fields user={}", username);
            throw new AuthorizationException("Username e password obbligatori");
        }
        Utenti user = findByUsername(username);
        if (user == null) {
            LOGGER.warn("event=LOGIN_FAILED reason=unknown_user user={}", username);
            throw new AuthorizationException("Credenziali errate");
        }
        if (!PasswordHasher.verify(password, user.getPasswordHash())) {
            LOGGER.warn("event=LOGIN_FAILED reason=bad_password user={}", username);
            throw new AuthorizationException("Credenziali errate");
        }
        if (!user.isActive()) {
            LOGGER.warn("event=LOGIN_FAILED reason=inactive user={}", username);
            throw new AuthorizationException("Account disattivato, contattare l'amministratore");
        }
        Sessione session = sessions.create(user);
        LOGGER.info("event=LOGIN_SUCCESS user={} role={} route={}",
                user.getUsername(), user.getRole(), AccessControl.homeRoute(user.getRole()));
        return session;
    }

    /**
     * Destroys the current session (FR-03): after logout every protected
     * route redirects to the login page.
     */
    public void logout(Sessione session) {
        if (session == null) {
            return;
        }
        Utenti user = session.getUser();
        user.logout();
        sessions.invalidate(session.getToken());
        LOGGER.info("event=LOGOUT user={} role={}", user.getUsername(), user.getRole());
    }

    // ------------------------------------------------------------------
    // Registration (FR-02)
    // ------------------------------------------------------------------

    /**
     * Self-registration of a new active CLIENT account.
     *
     * @throws ValidationException   when the data is not valid
     * @throws ConflictException     when the username is already in use
     */
    public Utenti registerCliente(String username, String password, String fullName, String email) {
        validateCredentials(username, password, fullName);
        if (findByUsername(username) != null) {
            throw new ConflictException("Lo username '" + username + "' e' gia' in uso");
        }
        Cliente cliente = new Cliente(username.trim(), PasswordHasher.hash(password), fullName.trim(), email);
        users.insert(cliente);
        LOGGER.info("event=CLIENT_REGISTERED user={} id={}", cliente.getUsername(), cliente.getId());
        return cliente;
    }

    // ------------------------------------------------------------------
    // Account management (FR-05, ADMIN only)
    // ------------------------------------------------------------------

    /**
     * Creates a staff account (GESTORE or ADMIN): only the ADMIN can do it.
     */
    public Utenti createStaff(Sessione session, String username, String password,
                              String fullName, Ruolo role) {
        Utenti actor = access.requireAdmin(session);
        if (role == null || role == Ruolo.CLIENTE) {
            throw new ValidationException("Un account staff deve avere ruolo GESTORE o ADMIN");
        }
        validateCredentials(username, password, fullName);
        if (findByUsername(username) != null) {
            throw new ConflictException("Lo username '" + username + "' e' gia' in uso");
        }
        Utenti staff = switch (role) {
            case GESTORE -> new Gestore(username.trim(), PasswordHasher.hash(password), fullName.trim(), null);
            case ADMIN -> new Admin(username.trim(), PasswordHasher.hash(password), fullName.trim(), null);
            case CLIENTE -> throw new ValidationException("Un account staff deve avere ruolo GESTORE o ADMIN");
        };
        users.insert(staff);
        LOGGER.info("event=STAFF_CREATED user={} role={} by={}",
                staff.getUsername(), role, actor.getUsername());
        return staff;
    }

    /**
     * Activates / deactivates an account: only the ADMIN and never on itself.
     * A deactivated account cannot log in and loses its active sessions.
     */
    public Utenti setActive(Sessione session, Long userId, boolean active) {
        Utenti actor = access.requireAdmin(session);
        if (userId == null || userId.equals(actor.getId())) {
            throw new ValidationException("Non e' possibile disattivare il proprio account");
        }
        Utenti target = users.findById(userId)
                .orElseThrow(() -> new ValidationException("Account inesistente con id=" + userId));
        target.setActive(active);
        users.update(target);
        if (!active) {
            sessions.invalidateUser(target.getId());
        }
        LOGGER.info("event=ACCOUNT_STATE_CHANGED user={} active={} by={}",
                target.getUsername(), active, actor.getUsername());
        return target;
    }

    /**
     * Updates the profile and role of a staff account (FR-05): only the ADMIN
     * can do it. The password is changed only when a new one is provided.
     */
    public Utenti updateStaff(Sessione session, Long userId, String fullName, Ruolo role, String newPassword) {
        Utenti actor = access.requireAdmin(session);
        if (userId == null) {
            throw new ValidationException("Account da modificare obbligatorio");
        }
        Utenti target = users.findById(userId)
                .orElseThrow(() -> new ValidationException("Account inesistente con id=" + userId));
        if (target.getRole() != Ruolo.ADMIN && target.getRole() != Ruolo.GESTORE) {
            throw new ValidationException("E' possibile modificare solo gli account dello staff");
        }
        if (role == null || role == Ruolo.CLIENTE) {
            throw new ValidationException("Un account staff deve avere ruolo GESTORE o ADMIN");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new ValidationException("Nome e cognome obbligatori");
        }
        boolean passwordChange = newPassword != null && !newPassword.isBlank();
        if (passwordChange && newPassword.length() < 4) {
            throw new ValidationException("La password deve avere almeno 4 caratteri");
        }
        if (userId.equals(actor.getId()) && role != Ruolo.ADMIN) {
            throw new ValidationException("Non e' possibile cambiare il ruolo del proprio account");
        }
        boolean roleChanged = target.getRole() != role;
        target.setFullName(fullName.trim());
        target.setRole(role);
        if (passwordChange) {
            target.setPasswordHash(PasswordHasher.hash(newPassword));
        }
        users.update(target);
        if (userId.equals(actor.getId())) {
            actor.setFullName(target.getFullName());
        } else if (roleChanged || passwordChange) {
            sessions.invalidateUser(target.getId());
        }
        LOGGER.info("event=STAFF_UPDATED user={} role={} passwordChanged={} by={}",
                target.getUsername(), role, passwordChange, actor.getUsername());
        return target;
    }

    /** Every staff account (ADMIN and GESTORE). */
    public List<Utenti> listStaff() {
        return users.findAll().stream()
                .filter(u -> u.getRole() == Ruolo.ADMIN || u.getRole() == Ruolo.GESTORE)
                .toList();
    }

    /** Every CLIENT account. */
    public List<Utenti> listClienti() {
        return users.findAll().stream()
                .filter(u -> u.getRole() == Ruolo.CLIENTE)
                .toList();
    }

    public Utenti findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        String key = username.trim().toLowerCase(Locale.ROOT);
        return users.findAll().stream()
                .filter(u -> u.getUsername() != null
                        && u.getUsername().toLowerCase(Locale.ROOT).equals(key))
                .findFirst()
                .orElse(null);
    }

    // ------------------------------------------------------------------
    // Validation
    // ------------------------------------------------------------------

    private void validateCredentials(String username, String password, String fullName) {
        if (username == null || username.isBlank()) {
            throw new ValidationException("Username obbligatorio");
        }
        if (username.trim().length() < 3) {
            throw new ValidationException("Lo username deve avere almeno 3 caratteri");
        }
        if (password == null || password.length() < 4) {
            throw new ValidationException("La password deve avere almeno 4 caratteri");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new ValidationException("Nome e cognome obbligatori");
        }
    }
}
