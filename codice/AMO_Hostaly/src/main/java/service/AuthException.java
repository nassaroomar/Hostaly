package service;

/**
 * Base class of every authentication / authorization error.
 */
public abstract class AuthException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    protected AuthException(String message) {
        super(message);
    }
}
