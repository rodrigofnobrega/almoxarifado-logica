package almoxarifado.model;

import java.time.LocalDate;

/** Lote de um item. Só o ItemEntity altera a quantidade, mantendo as invariantes dele. */
public class LotEntity {
    private int quantity;
    /** null quando o lote não tem validade (vai para o fim da fila FEFO). */
    private final LocalDate expiresAt;

    LotEntity(int quantity, LocalDate expiresAt) {
        this.quantity = quantity;
        this.expiresAt = expiresAt;
    }

    public int getQuantity() { return quantity; }

    public LocalDate getExpiresAt() { return expiresAt; }

    public boolean isExpired(LocalDate today) { return expiresAt != null && expiresAt.isBefore(today); }

    void decrease(int amount) { quantity -= amount; }

    @Override
    public String toString() {
        return quantity + " un. " + (expiresAt != null ? "vence " + expiresAt : "sem validade");
    }
}
