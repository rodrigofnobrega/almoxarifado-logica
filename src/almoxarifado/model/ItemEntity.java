package almoxarifado.model;

import almoxarifado.exception.ItemNotActiveException;
import almoxarifado.exception.NotAvailableQuantityException;
import almoxarifado.exception.OperationErrorException;

import java.time.LocalDateTime;

public class ItemEntity implements Identifiable {
    private final /*@ spec_public @*/ long id; //@ in identifier;
    //@ public represents identifier = id;
    private /*@ spec_public @*/ String name;
    /*
     * Código patrimonial guardado como long + flag em vez de Long: com um campo Long e um enum alcançável
     * (UserEntity.role), o ESC do OpenJML 21.0.29 gera axiomas contraditórios e "prova" qualquer contrato.
     */
    private /*@ spec_public @*/ long assetCode;
    private /*@ spec_public @*/ boolean hasAssetCode;
    //@ public model boolean lowStock;
    private /*@ spec_public @*/ int quantity; //@ in lowStock;
    private /*@ spec_public @*/ int minimumStockLevel; //@ in lowStock;
    //@ public represents lowStock = quantity <= minimumStockLevel;
    private /*@ spec_public @*/ String type;
    private final /*@ spec_public @*/ LocalDateTime createdAt;
    private /*@ spec_public @*/ LocalDateTime updatedAt;
    private /*@ spec_public @*/ boolean available;
    private final /*@ spec_public @*/ UserEntity createdBy;
    private /*@ spec_public nullable @*/ RecordEntity lastRecord;

    //@ public invariant quantity >= 0;
    //@ public invariant available <==> (quantity > 0);
    //@ public invariant minimumStockLevel >= 0;
    //@ public invariant hasAssetCode ==> assetCode >= 0;
    //@ public initially lastRecord == null;

    /*@ public normal_behavior
      @   requires id >= 1;
      @   requires quantity >= 0 && minimumStockLevel >= 0;
      @   requires assetCode == null || assetCode.longValue() >= 0;
      @   ensures this.id == id && this.name == name && this.type == type;
      @   ensures this.quantity == quantity && this.minimumStockLevel == minimumStockLevel;
      @   ensures this.hasAssetCode == (assetCode != null);
      @   ensures assetCode != null ==> this.assetCode == assetCode.longValue();
      @   ensures this.available == (quantity > 0);
      @   ensures this.lastRecord == null;
      @*/
    public /*@ pure @*/ ItemEntity(long id, String name, /*@ nullable @*/ Long assetCode, int quantity, int minimumStockLevel,
                      String type, UserEntity createdBy) {
        this.id = id;
        this.name = name;
        this.quantity = quantity;
        this.minimumStockLevel = minimumStockLevel;
        this.type = type;
        this.createdBy = createdBy;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
        this.available = quantity > 0;
        // Chamado por último: antes disso createdBy ainda é null e o ESC assume os campos non-null de this na chamada.
        setAssetCode(assetCode);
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
    //@     ensures hasAssetCode ==> \result != null && \result.longValue() == assetCode;
    //@     ensures !hasAssetCode ==> \result == null;
    public /*@ pure nullable @*/ Long getAssetCode() { return hasAssetCode ? assetCode : null; }

    //@ public normal_behavior
    //@     requires assetCode == null || assetCode.longValue() >= 0;
    //@     assignable this.hasAssetCode, this.assetCode;
    //@     ensures this.hasAssetCode == (assetCode != null);
    //@     ensures assetCode != null ==> this.assetCode == assetCode.longValue();
    public void setAssetCode(/*@ nullable @*/ Long assetCode) {
        this.hasAssetCode = assetCode != null;
        this.assetCode = hasAssetCode ? assetCode : 0;
    }

    //@ public normal_behavior
    //@     ensures \result == quantity;
    public /*@ pure @*/ int getQuantity() { return quantity; }

    //@ public normal_behavior
    //@     requires quantity >= 0;
    //@     assignable this.quantity, this.available;
    //@     ensures this.quantity == quantity;
    public void setQuantity(int quantity) {
        this.quantity = quantity;
        this.available = quantity > 0;
    }

    //@ public normal_behavior
    //@     ensures \result == minimumStockLevel;
    public /*@ pure @*/ int getMinimumStockLevel() { return minimumStockLevel; }

    //@ public normal_behavior
    //@     requires minimumStockLevel >= 0;
    //@     assignable this.minimumStockLevel;
    //@     ensures this.minimumStockLevel == minimumStockLevel;
    public void setMinimumStockLevel(int minimumStockLevel) { this.minimumStockLevel = minimumStockLevel; }

    //@ public normal_behavior
    //@     ensures \result == type;
    public /*@ pure @*/ String getType() { return type; }

    //@ public normal_behavior
    //@     assignable this.type;
    //@     ensures this.type == type;
    public void setType(String type) { this.type = type; }

    //@ public normal_behavior
    //@     ensures \result == createdAt;
    public /*@ pure @*/ LocalDateTime getCreatedAt() { return createdAt; }

    //@ public normal_behavior
    //@     ensures \result == updatedAt;
    public /*@ pure @*/ LocalDateTime getUpdatedAt() { return updatedAt; }

    //@ public normal_behavior
    //@     assignable this.updatedAt;
    //@     ensures this.updatedAt == updatedAt;
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    //@ public normal_behavior
    //@     ensures \result == available;
    public /*@ pure @*/ boolean isAvailable() { return available; }

    //@ public normal_behavior
    //@     ensures \result == createdBy;
    public /*@ pure @*/ UserEntity getCreatedBy() { return createdBy; }

    //@ public normal_behavior
    //@     ensures \result == lastRecord;
    public /*@ pure nullable @*/ RecordEntity getLastRecord() { return lastRecord; }

    //@ public normal_behavior
    //@     assignable this.lastRecord;
    //@     ensures this.lastRecord == lastRecord;
    public void setLastRecord(RecordEntity lastRecord) { this.lastRecord = lastRecord; }

    // Alterações de quantidade ficam na entidade: com 'assignable this.campo' o ESC aplica o frame em quem chama;
    // com 'assignable item.campo' (item recebido como parâmetro) o chamador fica inviável.
    /*@ public normal_behavior
      @   requires amount > 0;
      @   requires amount <= Integer.MAX_VALUE - quantity;
      @   assignable this.quantity, this.available;
      @   ensures quantity == \old(quantity) + amount;
      @   ensures available;
      @ also public exceptional_behavior
      @   requires amount <= 0 || amount > Integer.MAX_VALUE - quantity;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    public void increaseQuantity(int amount) {
        if (amount <= 0 || amount > Integer.MAX_VALUE - quantity) {
            throw new OperationErrorException();
        }
        quantity = quantity + amount;
        available = true;
    }

    /*@ public normal_behavior
      @   requires amount > 0;
      @   requires amount <= Integer.MAX_VALUE - quantity;
      @   assignable this.quantity, this.available, this.updatedAt;
      @   ensures quantity == \old(quantity) + amount;
      @   ensures available;
      @ also public exceptional_behavior
      @   requires amount <= 0 || amount > Integer.MAX_VALUE - quantity;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    public void restock(int amount) {
        increaseQuantity(amount);
        updatedAt = LocalDateTime.now();
    }

    /*@ public normal_behavior
      @   requires amount > 0;
      @   requires amount <= quantity;
      @   assignable this.quantity, this.available;
      @   ensures quantity == \old(quantity) - amount;
      @   ensures available == (\old(available) && quantity > 0);
      @ also public exceptional_behavior
      @   requires amount <= 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires amount > 0;
      @   requires amount > quantity;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    public void decreaseQuantity(int amount) {
        if (amount <= 0) {
            throw new OperationErrorException();
        }
        if (amount > quantity) {
            throw new OperationErrorException("Não há itens disponiveis suficientes para realizar a exclusão.");
        }
        //@ assert 0 < amount && amount <= quantity;
        quantity = quantity - amount;
        if (quantity == 0) {
            available = false;
        }
    }

    /** @return true se o consumo fez o item chegar ao estoque mínimo (aviso de estoque baixo). */
    /*@ public exceptional_behavior
      @   requires !available;
      @   assignable \nothing;
      @   signals_only ItemNotActiveException;
      @ also public exceptional_behavior
      @   requires available && amount > quantity;
      @   assignable \nothing;
      @   signals_only NotAvailableQuantityException;
      @ also public exceptional_behavior
      @   requires available && amount <= quantity && amount <= 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires available && 0 < amount && amount <= quantity;
      @   assignable this.quantity, this.available;
      @   ensures quantity == \old(quantity) - amount;
      @   ensures available == (quantity > 0);
      @   ensures \result <==> (\old(quantity) > minimumStockLevel && quantity <= minimumStockLevel);
      @*/
    public boolean consume(int amount) {
        if (!available) {
            throw new ItemNotActiveException();
        }
        if (amount > quantity) {
            throw new NotAvailableQuantityException("Quantidade de itens disponiveis insuficientes.");
        }

        boolean wasAboveMinimum = quantity > minimumStockLevel;

        decreaseQuantity(amount);
        //@ assert quantity == \old(quantity) - amount;

        return wasAboveMinimum && quantity <= minimumStockLevel;
    }

    // Fora do ESC: o contrato herdado de Object.toString exige \result.chars == modelString, que nenhuma
    // sobrescrita consegue provar (falha até com return "x").
    @Override
    public /*@ skipesc @*/ String toString() {
        return "#" + id + " " + name
                + (hasAssetCode ? " [patrimônio " + assetCode + "]" : "")
                + " qtd=" + quantity + " " + type
                + " min=" + minimumStockLevel
                + (available ? "" : " (indisponível)");
    }
}
