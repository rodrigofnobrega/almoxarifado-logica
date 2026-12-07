package almoxarifado.exception;

public class NotAvailableQuantityException extends RuntimeException {

    //@ public normal_behavior
    public /*@ pure @*/ NotAvailableQuantityException() {
        super("Não há quantidades disponíveis suficientes para este objeto.");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ NotAvailableQuantityException(String message) {
        super(message);
    }
}
