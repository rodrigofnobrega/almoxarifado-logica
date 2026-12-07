package almoxarifado.model;

public interface Identifiable {
    //@ public model instance long identifier;

    //@ public normal_behavior
    //@     ensures \result == identifier;
    /*@ pure @*/ long getId();
}
