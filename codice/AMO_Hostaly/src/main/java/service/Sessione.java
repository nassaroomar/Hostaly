package service;

import java.time.Instant;
import java.util.UUID;

import model.Utenti;

/**
 * An authenticated user session: opaque token + user + timestamps.
 * Created on login, destroyed on logout (FR-01 / FR-03).
 *
 * Once invalidated the object is flagged, so even a stale reference kept by
 * a caller is no longer accepted by the access control.
 */
public final class Sessione {

    private final String token;
    private final Utenti user;
    private final Instant createdAt;
    private Instant expiresAt;
    private volatile boolean valid = true;

    public Sessione(Utenti user, Instant createdAt, Instant expiresAt) {
        if (user == null) {
            throw new AuthorizationException("Operazione consentita solo a un utente autenticato");
        }
        this.token = UUID.randomUUID().toString();
        this.user = user;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String getToken() {
        return token;
    }

    public Utenti getUser() {
        return user;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    /** False once logged out, expired or forcibly invalidated. */
    public boolean isValid() {
        return valid;
    }

    void invalidate() {
        this.valid = false;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    /** Sliding expiration: every valid access extends the session. */
    public void extend(Instant newExpiry) {
        this.expiresAt = newExpiry;
    }

    @Override
    public String toString() {
        return "Sessione[" + user.getUsername() + "/" + user.getRole()
                + (valid ? "" : ", invalidated") + "]";
    }
}
