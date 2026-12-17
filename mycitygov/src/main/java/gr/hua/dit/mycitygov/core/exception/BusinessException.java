package gr.hua.dit.mycitygov.core.exception;

/**
 * Expected business rule violation. Its message is safe to show to the user.
 */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
