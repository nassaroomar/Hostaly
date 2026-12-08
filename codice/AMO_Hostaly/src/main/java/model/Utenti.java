package model;

import enums.Ruolo;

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
        // TODO implement here
        return false;
    }

    /**
     *
     */
    public void logout() {
        // TODO implement here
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
