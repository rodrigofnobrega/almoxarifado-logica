package almoxarifado.exception;

public class PasswordInvalidException extends RuntimeException {

    //@ public normal_behavior
    public /*@ pure @*/ PasswordInvalidException() {
        super("Erro nas validações de senha");
    }

    //@ public normal_behavior
    //-RAC@ ensures standardThrowable(message);
    public /*@ pure @*/ PasswordInvalidException(String message) {
        super(message);
    }
}
