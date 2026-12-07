package almoxarifado.exception;

public class EntityNotFoundException extends RuntimeException {

    //@ public normal_behavior
    public /*@ pure @*/ EntityNotFoundException() {
        super("Entidade não encontrada");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ EntityNotFoundException(String message) {
        super(message);
    }
}
