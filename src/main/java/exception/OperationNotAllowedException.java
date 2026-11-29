package exception;

public class OperationNotAllowedException extends BusinessException {
    public OperationNotAllowedException(String message) {
        super(message);
    }
}