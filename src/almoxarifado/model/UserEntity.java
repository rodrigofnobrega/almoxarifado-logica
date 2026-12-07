package almoxarifado.model;

public class UserEntity implements Identifiable {
    private final /*@ spec_public @*/ long id; //@ in identifier;
    //@ public represents identifier = id;
    private /*@ spec_public @*/ String name;
    private final /*@ spec_public @*/ String email;
    private /*@ spec_public @*/ String passwordHash;
    private /*@ spec_public @*/ boolean active;
    private /*@ spec_public @*/ Role role;

    //@ public initially active;

    /*@ public normal_behavior
      @   requires id >= 1;
      @   ensures this.id == id && this.name == name && this.email == email;
      @   ensures this.passwordHash == passwordHash && this.role == role;
      @   ensures this.active;
      @*/
    public /*@ pure @*/ UserEntity(long id, String name, String email, String passwordHash, Role role) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = true;
    }

    @Override
    public /*@ pure @*/ long getId() { return id; }

    //@ public normal_behavior
    //@     ensures \result == name;
    public /*@ pure @*/ String getName() { return name; }

    //@ public normal_behavior
    //@     assignable this.name;
    //@     ensures this.name == name;
    public void setName(String name) { this.name = name; }

    //@ public normal_behavior
    //@     ensures \result == email;
    public /*@ pure @*/ String getEmail() { return email; }

    //@ public normal_behavior
    //@     ensures \result == passwordHash;
    public /*@ pure @*/ String getPasswordHash() { return passwordHash; }

    //@ public normal_behavior
    //@     assignable this.passwordHash;
    //@     ensures this.passwordHash == passwordHash;
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    //@ public normal_behavior
    //@     ensures \result == active;
    public /*@ pure @*/ boolean isActive() { return active; }

    //@ public normal_behavior
    //@     assignable this.active;
    //@     ensures this.active == active;
    public void setActive(boolean active) { this.active = active; }

    //@ public normal_behavior
    //@     ensures \result == role;
    public /*@ pure @*/ Role getRole() { return role; }

    //@ public normal_behavior
    //@     assignable this.role;
    //@     ensures this.role == role;
    public void setRole(Role role) { this.role = role; }

    //@ public normal_behavior
    //@     ensures \result <==> role == Role.ADMIN;
    public /*@ pure @*/ boolean isAdmin() { return role == Role.ADMIN; }

    // Fora do ESC: o contrato herdado de Object.toString exige \result.chars == modelString, que nenhuma
    // sobrescrita consegue provar (falha até com return "x").
    @Override
    public /*@ skipesc @*/ String toString() {
        return "#" + id + " " + name + " <" + email + "> " + role + (active ? "" : " (inativo)");
    }
}
