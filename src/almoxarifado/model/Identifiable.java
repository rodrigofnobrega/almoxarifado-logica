package almoxarifado.model;

public interface Identifiable {
    //@ public model instance long identifier;
    //@ public instance invariant identifier >= 1;

    //@ public normal_behavior
    //@     ensures \result == identifier;
    /*@ pure @*/ long getId();
}
