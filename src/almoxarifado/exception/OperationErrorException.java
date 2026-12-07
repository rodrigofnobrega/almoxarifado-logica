package almoxarifado.exception;

public class OperationErrorException extends RuntimeException {

    //@ public normal_behavior
    public /*@ pure @*/ OperationErrorException() {
        super("Erro ao realizar operação");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ OperationErrorException(String message) {
        super(message);
    }
}
