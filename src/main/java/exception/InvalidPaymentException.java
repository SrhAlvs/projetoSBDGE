package exception;

public class InvalidPaymentException extends BusinessException {
    public InvalidPaymentException(String message) {
        super(message);
    }
}