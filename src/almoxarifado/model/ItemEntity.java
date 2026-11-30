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
 * Item de consumo com estoque em lotes. A quantidade só muda pelos métodos daqui, que mantêm:
 * <ul>
 *   <li>quantity == soma das quantidades dos lotes;</li>
 *   <li>todo lote tem quantidade > 0 e os lotes estão em ordem de validade (sem validade por último);</li>
 *   <li>0 <= reserved <= quantity (reservado = soma das solicitações pendentes do item);</li>
 *   <li>isAvailable() <=> quantity > 0;</li>
 *   <li>com frozen (inventário aberto), só release e adjustTo alteram o estoque.</li>
 * </ul>
 */
public class ItemEntity {
    private final long id;
    private String name;
    /** Código patrimonial; null quando o item não possui código. */
    private Long assetCode;
    private int quantity;
    private int reserved;
    private final List<LotEntity> lots = new ArrayList<>();
    private int minimumStockLevel;
    private String type;
    private long unitCostCents;
    private boolean frozen;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final UserEntity createdBy;
    private RecordEntity lastRecord;

    /** Nasce sem estoque; a entrada é feita com addLot. */
    public ItemEntity(long id, String name, Long assetCode, int minimumStockLevel, String type, long unitCostCents,
                      UserEntity createdBy) {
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
    public void addLot(int amount, LocalDate expiresAt) {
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

    private void insertLot(int amount, LocalDate expiresAt) {
        int newQuantity = Math.addExact(quantity, amount); // estoura antes de mexer na lista
        int i = 0;
        while (i < lots.size() && !expiresBefore(expiresAt, lots.get(i).getExpiresAt())) {
            i++;
        }
        lots.add(i, new LotEntity(amount, expiresAt));
        quantity = newQuantity;
    }

    /** Requer 0 < amount <= quantity; tira dos primeiros lotes (os que vencem antes). */
    private void takeFefo(int amount) {
        int remaining = amount;
        while (remaining > 0) {
            LotEntity first = lots.get(0);
            int taken = Math.min(first.getQuantity(), remaining);
            first.decrease(taken);
            if (first.getQuantity() == 0) {
                lots.remove(0);
            }
            remaining -= taken;
        }
        quantity -= amount;
    }

    /** a vence estritamente antes de b; null = nunca vence. */
    private static boolean expiresBefore(LocalDate a, LocalDate b) {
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

    public long getId() { return id; }

    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public Long getAssetCode() { return assetCode; }

    public void setAssetCode(Long assetCode) { this.assetCode = assetCode; }

    public int getQuantity() { return quantity; }

    public int getReserved() { return reserved; }

    public int getFreeQuantity() { return quantity - reserved; }

    public List<LotEntity> getLots() { return Collections.unmodifiableList(lots); }

    public int getMinimumStockLevel() { return minimumStockLevel; }

    public void setMinimumStockLevel(int minimumStockLevel) { this.minimumStockLevel = minimumStockLevel; }

    public String getType() { return type; }

    public void setType(String type) { this.type = type; }

    public long getUnitCostCents() { return unitCostCents; }

    public void setUnitCostCents(long unitCostCents) { this.unitCostCents = unitCostCents; }

    public boolean isFrozen() { return frozen; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public boolean isAvailable() { return quantity > 0; }

    public UserEntity getCreatedBy() { return createdBy; }

    public RecordEntity getLastRecord() { return lastRecord; }

    public void setLastRecord(RecordEntity lastRecord) { this.lastRecord = lastRecord; }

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
