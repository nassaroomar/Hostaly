package service;

/**
 * The submitted data does not satisfy the validation rules.
 */
public class ValidationException extends AuthException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
