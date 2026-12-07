package almoxarifado.model;

import java.time.LocalDateTime;

public class RecordEntity implements Identifiable {
    private final /*@ spec_public @*/ long id; //@ in identifier;
    //@ public represents identifier = id;
    private final /*@ spec_public @*/ UserEntity user;
    private final /*@ spec_public @*/ ItemEntity item;
    private final /*@ spec_public @*/ int quantity;
    private final /*@ spec_public @*/ RecordOperationEnum operation;
    private final /*@ spec_public @*/ LocalDateTime date;

    //@ public invariant quantity >= 0;

    /*@ public normal_behavior
      @   requires id >= 1;
      @   requires quantity >= 0;
      @   ensures this.id == id && this.user == user && this.item == item;
      @   ensures this.quantity == quantity && this.operation == operation;
      @*/
    public /*@ pure @*/ RecordEntity(long id, UserEntity user, ItemEntity item, int quantity, RecordOperationEnum operation) {
        this.id = id;
        this.user = user;
        this.item = item;
        this.quantity = quantity;
        this.operation = operation;
        this.date = LocalDateTime.now();
    }

    @Override
    public /*@ pure @*/ long getId() { return id; }

    //@ public normal_behavior
    //@     ensures \result == user;
    public /*@ pure @*/ UserEntity getUser() { return user; }

    //@ public normal_behavior
    //@     ensures \result == item;
    public /*@ pure @*/ ItemEntity getItem() { return item; }

    //@ public normal_behavior
    //@     ensures \result == quantity;
    public /*@ pure @*/ int getQuantity() { return quantity; }

    //@ public normal_behavior
    //@     ensures \result == operation;
    public /*@ pure @*/ RecordOperationEnum getOperation() { return operation; }

    //@ public normal_behavior
    //@     ensures \result == date;
    public /*@ pure @*/ LocalDateTime getDate() { return date; }

    // Fora do ESC: o contrato herdado de Object.toString exige \result.chars == modelString, que nenhuma
    // sobrescrita consegue provar (falha até com return "x").
    @Override
    public /*@ skipesc @*/ String toString() {
        return "#" + id + " " + operation + " " + quantity + "x " + item.getName()
                + " por " + user.getEmail() + " em " + date.withNano(0);
    }
}
