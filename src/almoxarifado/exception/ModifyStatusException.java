package almoxarifado.exception;

public class ModifyStatusException extends RuntimeException {
    //@ public normal_behavior
    public /*@ pure @*/ ModifyStatusException() {
        super("Não é possível alterar o status da solicitação");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ ModifyStatusException(String message) {
        super(message);
    }
}
