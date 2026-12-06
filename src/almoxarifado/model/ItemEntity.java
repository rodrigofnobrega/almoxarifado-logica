package almoxarifado.model;

import java.time.LocalDateTime;

public class ItemEntity {
    private final /*@ spec_public @*/ long id;
    private /*@ spec_public @*/ String name;
    /*
     * Código patrimonial guardado como long + flag em vez de Long: com um campo Long e um enum alcançável
     * (UserEntity.role), o ESC do OpenJML 21.0.29 gera axiomas contraditórios e "prova" qualquer contrato.
     */
    private /*@ spec_public @*/ long assetCode;
    private /*@ spec_public @*/ boolean hasAssetCode;
    private /*@ spec_public @*/ int quantity;
    private int minimumStockLevel;
    private String type;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private /*@ spec_public @*/ boolean available;
    private final UserEntity createdBy;
    private /*@ spec_public nullable @*/ RecordEntity lastRecord;

    public ItemEntity(long id, String name, Long assetCode, int quantity, int minimumStockLevel,
                      String type, UserEntity createdBy) {
        this.id = id;
        this.name = name;
        setAssetCode(assetCode);
        this.quantity = quantity;
        this.minimumStockLevel = minimumStockLevel;
        this.type = type;
        this.createdBy = createdBy;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
        this.available = true;
    }

    //@ public normal_behavior
    //@     ensures \result == id;
    public /*@ pure @*/ long getId() { return id; }

    //@ public normal_behavior
    //@     ensures \result == name;
    public /*@ pure @*/ String getName() { return name; }

    public void setName(String name) { this.name = name; }

    //@ public normal_behavior
    //@     ensures hasAssetCode ==> \result != null && \result.longValue() == assetCode;
    //@     ensures !hasAssetCode ==> \result == null;
    public /*@ pure nullable @*/ Long getAssetCode() { return hasAssetCode ? assetCode : null; }

    public void setAssetCode(Long assetCode) {
        this.hasAssetCode = assetCode != null;
        this.assetCode = hasAssetCode ? assetCode : 0;
    }

    //@ public normal_behavior
    //@     ensures \result == quantity;
    public /*@ pure @*/ int getQuantity() { return quantity; }

    //@ public normal_behavior
    //@     assignable this.quantity;
    //@     ensures this.quantity == quantity;
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public /*@ pure @*/ int getMinimumStockLevel() { return minimumStockLevel; }

    public void setMinimumStockLevel(int minimumStockLevel) { this.minimumStockLevel = minimumStockLevel; }

    public String getType() { return type; }

    public void setType(String type) { this.type = type; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    //@ public normal_behavior
    //@     ensures \result == available;
    public /*@ pure @*/ boolean isAvailable() { return available; }

    //@ public normal_behavior
    //@     assignable this.available;
    //@     ensures this.available == available;
    public void setAvailable(boolean available) { this.available = available; }

    public UserEntity getCreatedBy() { return createdBy; }

    public RecordEntity getLastRecord() { return lastRecord; }

    //@ public normal_behavior
    //@     assignable this.lastRecord;
    //@     ensures this.lastRecord == lastRecord;
    public void setLastRecord(RecordEntity lastRecord) { this.lastRecord = lastRecord; }

    @Override
    public String toString() {
        return "#" + id + " " + name
                + (hasAssetCode ? " [patrimônio " + assetCode + "]" : "")
                + " qtd=" + quantity + " " + type
                + " min=" + minimumStockLevel
                + (available ? "" : " (indisponível)");
    }
}
