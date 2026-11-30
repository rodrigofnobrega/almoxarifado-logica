package almoxarifado.model;

import java.time.LocalDate;

/** Lote de um item. Só o ItemEntity altera a quantidade, mantendo as invariantes dele. */
public class LotEntity {
    private /*@ spec_public @*/ int quantity;
    /** null quando o lote não tem validade (vai para o fim da fila FEFO). */
    private final /*@ spec_public nullable @*/ LocalDate expiresAt;

    //@ public invariant quantity > 0;
    //@ public constraint expiresAt == \old(expiresAt);

    //@ requires quantity > 0;
    //@ ensures this.quantity == quantity && this.expiresAt == expiresAt;
    LotEntity(int quantity, /*@ nullable @*/ LocalDate expiresAt) {
        this.quantity = quantity;
        this.expiresAt = expiresAt;
    }

    //@ ensures \result == quantity;
    public /*@ pure @*/ int getQuantity() { return quantity; }

    //@ ensures \result == expiresAt;
    public /*@ pure nullable @*/ LocalDate getExpiresAt() { return expiresAt; }

    public /*@ pure @*/ boolean isExpired(LocalDate today) { return expiresAt != null && expiresAt.isBefore(today); }

    //@ requires 0 < amount && amount < quantity;
    //@ assignable this.quantity;
    //@ ensures quantity == \old(quantity) - amount;
    void decrease(int amount) { quantity -= amount; }

    @Override
    public String toString() {
        return quantity + " un. " + (expiresAt != null ? "vence " + expiresAt : "sem validade");
    }
}
