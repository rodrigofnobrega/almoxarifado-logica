package almoxarifado.model;

import almoxarifado.exception.ItemNotActiveException;
import almoxarifado.exception.NotAvailableQuantityException;
import almoxarifado.exception.OperationErrorException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Item de consumo com estoque em lotes. A quantidade só muda pelos métodos daqui.
 * Com frozen (inventário aberto), só release e adjustTo alteram o estoque.
 */
public class ItemEntity {
    private final /*@ spec_public @*/ long id;
    private String name;
    /** Código patrimonial; null quando o item não possui código. */
    private /*@ nullable @*/ Long assetCode;
    private /*@ spec_public @*/ int quantity;
    private /*@ spec_public @*/ int reserved;
    private final /*@ spec_public @*/ List<LotEntity> lots = new ArrayList<>();
    private /*@ spec_public @*/ int minimumStockLevel;
    private String type;
    private /*@ spec_public @*/ long unitCostCents;
    private boolean frozen;
    private final /*@ spec_public @*/ LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final /*@ spec_public @*/ UserEntity createdBy;
    private /*@ nullable @*/ RecordEntity lastRecord;

    /*@ public invariant (\forall int i; 0 <= i && i < lots.size(); lots.get(i) != null && lots.get(i).quantity > 0);
      @ public invariant quantity == (\sum int i; 0 <= i && i < lots.size(); lots.get(i).quantity);
      @ public invariant (\forall int i; 0 < i && i < lots.size();
      @                      !expiresBefore(lots.get(i).expiresAt, lots.get(i - 1).expiresAt));
      @ public invariant 0 <= reserved && reserved <= quantity;
      @ public invariant getFreeQuantity() == quantity - reserved;
      @ public invariant isAvailable() <==> quantity > 0;
      @ public invariant minimumStockLevel >= 0 && unitCostCents >= 0;
      @ public constraint id == \old(id) && createdAt == \old(createdAt) && createdBy == \old(createdBy);
      @*/

    /** Nasce sem estoque; a entrada é feita com addLot. */
    //@ requires minimumStockLevel >= 0 && unitCostCents >= 0;
    //@ ensures this.id == id && this.createdBy == createdBy && quantity == 0 && reserved == 0 && lots.isEmpty();
    public ItemEntity(long id, String name, /*@ nullable @*/ Long assetCode, int minimumStockLevel, String type,
                      long unitCostCents, UserEntity createdBy) {
        this.id = id;
        this.name = name;
        this.assetCode = assetCode;
        this.minimumStockLevel = minimumStockLevel;
        this.type = type;
        this.unitCostCents = unitCostCents;
        this.createdBy = createdBy;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    // --- estoque ---

    /** Entrada: insere o lote na posição FEFO (depois dos lotes que vencem no mesmo dia ou antes). */
    public void addLot(int amount, /*@ nullable @*/ LocalDate expiresAt) {
        requireNotFrozen();
        if (amount <= 0) {
            throw new OperationErrorException("Quantidade deve ser positiva.");
        }
        insertLot(amount, expiresAt);
    }

    /** true se consume(amount) teria sucesso. */
    public boolean canConsume(int amount) {
        return !frozen && amount > 0 && amount <= getFreeQuantity();
    }

    /** Saída direta: só pode usar unidades livres (não reservadas). */
    public void consume(int amount) {
        requireConsumable(amount, getFreeQuantity());
        takeFefo(amount);
    }

    /** Saída de unidades já reservadas por uma solicitação aceita. */
    public void consumeReserved(int amount) {
        requireConsumable(amount, reserved);
        reserved -= amount;
        takeFefo(amount);
    }

    public void reserve(int amount) {
        requireConsumable(amount, getFreeQuantity());
        reserved += amount;
    }

    public void release(int amount) {
        if (amount <= 0 || amount > reserved) {
            throw new OperationErrorException("Liberação de reserva inválida.");
        }
        reserved -= amount;
    }

    /** Exclusão lógica: zera o estoque. Não pode haver reserva pendente. @return unidades removidas. */
    public int removeAll() {
        requireNotFrozen();
        if (reserved > 0) {
            throw new OperationErrorException("Há " + reserved
                    + " unidade(s) reservada(s) em solicitações pendentes; resolva-as antes de excluir.");
        }
        int removed = quantity;
        lots.clear();
        quantity = 0;
        return removed;
    }

    public void freeze() {
        if (frozen) {
            throw new OperationErrorException("Item já está em inventário.");
        }
        frozen = true;
    }

    public void unfreeze() { frozen = false; }

    /** Ajuste de inventário: sobra entra como lote sem validade, falta sai por FEFO. */
    public void adjustTo(int counted) {
        if (!frozen) {
            throw new OperationErrorException("Ajuste só é permitido com inventário aberto.");
        }
        if (counted < reserved) {
            throw new OperationErrorException("Contagem (" + counted + ") menor que o reservado (" + reserved
                    + "); recuse solicitações pendentes antes.");
        }
        if (counted > quantity) {
            insertLot(counted - quantity, null);
        } else if (counted < quantity) {
            takeFefo(quantity - counted);
        }
    }

    //@ requires amount > 0;
    //@ ensures quantity == \old(quantity) + amount && lots.size() == \old(lots.size()) + 1;
    private void insertLot(int amount, /*@ nullable @*/ LocalDate expiresAt) {
        int newQuantity = Math.addExact(quantity, amount); // estoura antes de mexer na lista
        int i = 0;
        //@ maintaining 0 <= i && i <= lots.size();
        //@ maintaining (\forall int k; 0 <= k && k < i; !expiresBefore(expiresAt, lots.get(k).expiresAt));
        //@ decreasing lots.size() - i;
        while (i < lots.size() && !expiresBefore(expiresAt, lots.get(i).getExpiresAt())) {
            i++;
        }
        lots.add(i, new LotEntity(amount, expiresAt));
        quantity = newQuantity;
    }

    /** Tira dos primeiros lotes (os que vencem antes). */
    //@ requires 0 < amount && amount <= quantity - reserved;
    //@ ensures quantity == \old(quantity) - amount;
    private void takeFefo(int amount) {
        int remaining = amount;
        //@ maintaining 0 <= remaining && remaining <= quantity - reserved;
        //@ maintaining quantity == \old(quantity) - (amount - remaining);
        //@ maintaining quantity == (\sum int i; 0 <= i && i < lots.size(); lots.get(i).quantity);
        //@ maintaining (\forall int i; 0 <= i && i < lots.size(); lots.get(i) != null && lots.get(i).quantity > 0);
        //@ decreasing remaining;
        while (remaining > 0) {
            LotEntity first = lots.get(0);
            int taken = Math.min(first.getQuantity(), remaining);
            if (taken == first.getQuantity()) {
                lots.remove(0);
            } else {
                first.decrease(taken);
            }
            quantity -= taken;
            remaining -= taken;
        }
    }

    /** a vence estritamente antes de b; null = nunca vence. */
    //@ ensures a == null ==> !\result;
    //@ ensures a != null && b == null ==> \result;
    private static /*@ pure @*/ boolean expiresBefore(/*@ nullable @*/ LocalDate a, /*@ nullable @*/ LocalDate b) {
        if (a == null) {
            return false;
        }
        return b == null || a.isBefore(b);
    }

    private void requireConsumable(int amount, int limit) {
        if (quantity == 0) {
            throw new ItemNotActiveException();
        }
        requireNotFrozen();
        if (amount <= 0) {
            throw new OperationErrorException("Quantidade deve ser positiva.");
        }
        if (amount > limit) {
            throw new NotAvailableQuantityException("Quantidade de itens disponíveis insuficiente (livres: "
                    + getFreeQuantity() + ", reservados: " + reserved + ").");
        }
    }

    private void requireNotFrozen() {
        if (frozen) {
            throw new OperationErrorException("Item em inventário: movimentação bloqueada até fechar a contagem.");
        }
    }

    // --- acesso ---

    public /*@ pure @*/ long getId() { return id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public /*@ pure nullable @*/ Long getAssetCode() { return assetCode; }

    public void setAssetCode(/*@ nullable @*/ Long assetCode) { this.assetCode = assetCode; }

    public /*@ pure @*/ int getQuantity() { return quantity; }

    public /*@ pure @*/ int getReserved() { return reserved; }

    //@ ensures \result == quantity - reserved;
    public /*@ pure helper @*/ int getFreeQuantity() { return quantity - reserved; }

    public List<LotEntity> getLots() { return Collections.unmodifiableList(lots); }

    public /*@ pure @*/ int getMinimumStockLevel() { return minimumStockLevel; }

    //@ requires minimumStockLevel >= 0;
    public void setMinimumStockLevel(int minimumStockLevel) { this.minimumStockLevel = minimumStockLevel; }

    public String getType() { return type; }

    public void setType(String type) { this.type = type; }

    public /*@ pure @*/ long getUnitCostCents() { return unitCostCents; }

    //@ requires unitCostCents >= 0;
    public void setUnitCostCents(long unitCostCents) { this.unitCostCents = unitCostCents; }

    public boolean isFrozen() { return frozen; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    //@ ensures \result <==> quantity > 0;
    public /*@ pure helper @*/ boolean isAvailable() { return quantity > 0; }

    public UserEntity getCreatedBy() { return createdBy; }

    public /*@ pure nullable @*/ RecordEntity getLastRecord() { return lastRecord; }

    public void setLastRecord(/*@ nullable @*/ RecordEntity lastRecord) { this.lastRecord = lastRecord; }

    @Override
    public String toString() {
        return "#" + id + " " + name
                + (assetCode != null ? " [patrimônio " + assetCode + "]" : "")
                + " qtd=" + quantity + (reserved > 0 ? " (reservado " + reserved + ")" : "") + " " + type
                + " min=" + minimumStockLevel
                + String.format(" custo=R$ %d,%02d", unitCostCents / 100, unitCostCents % 100)
                + (frozen ? " (em inventário)" : "")
                + (isAvailable() ? "" : " (indisponível)");
    }
}
