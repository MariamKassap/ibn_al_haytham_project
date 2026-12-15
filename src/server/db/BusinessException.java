package server.db;

/**
 * Thrown when a request breaks a business rule (course full, duplicate registration, wrong password...).
 * Its message is safe to show to the user. Unexpected problems stay as SQLException.
 */
public class BusinessException extends Exception {
    public BusinessException(String message) {
        super(message);
    }
}
