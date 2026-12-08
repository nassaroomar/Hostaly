package model;

import enums.Ruolo;
import util.PasswordHasher;

/**
 * Abstract base class of every user of the system.
 * Generated from the class diagram and completed with the
 * fields and accessors that existed in the previous model.
 */
public abstract class Utenti {

    /**
     * Default constructor
     */
    public Utenti() {
    }

    /**
     * @param username
     * @param passwordHash
     * @param fullName
     * @param email
     */
    public Utenti(String username, String passwordHash, String fullName, String email) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.email = email;
        this.active = true;
    }

    protected Long id;

    protected String username;

    protected String passwordHash;

    protected String fullName;

    protected String email;

    protected Ruolo role;

    protected boolean active;

    /**
     * @param username
     * @param password
     * @return
     */
    public boolean login(String username, String password) {
        if (!this.active || username == null || password == null || this.passwordHash == null) {
            return false;
        }
        return username.trim().equalsIgnoreCase(this.username)
                && PasswordHasher.verify(password, this.passwordHash);
    }

    /**
     * Ends the current access. Session invalidation is handled by
     * {@code service.SessionManager}; subclasses may hook extra cleanup here.
     */
    public void logout() {
        // no local state to clear: sessions live in service.SessionManager
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Ruolo getRole() {
        return role;
    }

    public void setRole(Ruolo role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public String toString() {
        return fullName + " (" + getClass().getSimpleName() + ")";
    }
}
