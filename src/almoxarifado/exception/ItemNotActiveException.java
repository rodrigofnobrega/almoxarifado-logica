package almoxarifado.exception;

public class ItemNotActiveException extends RuntimeException {

    //@ public normal_behavior
    public /*@ pure @*/ ItemNotActiveException() {
        super("O item não está disponível");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ ItemNotActiveException(String message) {
        super(message);
    }
}
