package exception;

public class TicketAlreadyPaidException extends RuntimeException {
    public TicketAlreadyPaidException(String message) {
        super(message);
    }
}