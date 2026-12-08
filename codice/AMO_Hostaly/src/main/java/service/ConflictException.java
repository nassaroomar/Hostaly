package service;

/**
 * The requested resource already exists (duplicate username).
 */
public class ConflictException extends AuthException {

    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }
}
