package almoxarifado.exception;

public class UnauthorizedAccessException extends RuntimeException {

    //@ public normal_behavior
    public /*@ pure @*/ UnauthorizedAccessException() {
        super("O usuário está tentando acessar dados não autorizados");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ UnauthorizedAccessException(String message) {
        super(message);
    }
}
