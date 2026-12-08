package service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import model.Utenti;

/**
 * In-memory session store (FR-03): sessions are created at login,
 * invalidated at logout and expired after {@link #TIMEOUT}.
 *
 * A session obtained from {@link #find} is always live; once invalidated the
 * {@link Sessione} object itself is flagged so that a stale reference held by
 * a caller is rejected by {@link AccessControl} too.
 */
public final class SessionManager {

    public static final Duration TIMEOUT = Duration.ofMinutes(30);

    private static final Logger LOGGER = LogManager.getLogger(SessionManager.class);

    private final Map<String, Sessione> sessions = new ConcurrentHashMap<>();
    private final Clock clock;

    public SessionManager() {
        this(Clock.systemUTC());
    }

    /** Clock-injectable constructor, used by the tests to simulate expiry. */
    public SessionManager(Clock clock) {
        this.clock = clock;
    }

    private Instant now() {
        return clock.instant();
    }

    /** Creates a new session for the given user. */
    public Sessione create(Utenti user) {
        Instant now = now();
        Sessione session = new Sessione(user, now, now.plus(TIMEOUT));
        sessions.put(session.getToken(), session);
        LOGGER.info("event=SESSION_CREATED user={} role={}", user.getUsername(), user.getRole());
        return session;
    }

    /** Returns the live session for the token, empty if missing or expired. */
    public Optional<Sessione> find(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Sessione session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (session.isExpired(now())) {
            invalidate(token);
            LOGGER.info("event=SESSION_EXPIRED user={}", session.getUser().getUsername());
            return Optional.empty();
        }
        return Optional.of(session);
    }

    /** Invalidates the session (logout, FR-03). Returns true if it existed. */
    public boolean invalidate(String token) {
        Sessione removed = sessions.remove(token);
        if (removed == null) {
            return false;
        }
        removed.invalidate();
        LOGGER.info("event=SESSION_DESTROYED user={}", removed.getUser().getUsername());
        return true;
    }

    /** Invalidates every session of a user (e.g. account deactivated). */
    public void invalidateUser(Long userId) {
        if (userId == null) {
            return;
        }
        sessions.entrySet().removeIf(entry -> {
            Sessione session = entry.getValue();
            if (userId.equals(session.getUser().getId())) {
                session.invalidate();
                LOGGER.info("event=SESSION_DESTROYED user={} reason=user_updated",
                        session.getUser().getUsername());
                return true;
            }
            return false;
        });
    }

    public int activeCount() {
        return sessions.size();
    }

    public void clear() {
        sessions.values().forEach(Sessione::invalidate);
        sessions.clear();
    }
}
