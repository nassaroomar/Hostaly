package service;

/**
 * Access denied: wrong credentials, inactive account or role not allowed.
 */
public class AuthorizationException extends AuthException {

    private static final long serialVersionUID = 1L;

    public AuthorizationException(String message) {
        super(message);
    }
}
