package almoxarifado.model;

import java.time.LocalDateTime;

/** Contagem de inventário de um item. Fluxo: ABERTA -> CONCLUIDA | AGUARDANDO_APROVACAO -> CONCLUIDA | REJEITADA. */
public class InventoryCountEntity {
    private final long id;
    private final ItemEntity item;
    private final UserEntity openedBy;
    private final LocalDateTime openedAt;
    private InventoryStatusEnum status = InventoryStatusEnum.ABERTA;
    private int systemQuantity;
    private int countedQuantity;
    private String justification;
    private UserEntity countedBy;
    private UserEntity decidedBy;

    public InventoryCountEntity(long id, ItemEntity item, UserEntity openedBy) {
        this.id = id;
        this.item = item;
        this.openedBy = openedBy;
        this.openedAt = LocalDateTime.now();
    }

    public long getId() { return id; }

    public ItemEntity getItem() { return item; }

    public UserEntity getOpenedBy() { return openedBy; }

    public LocalDateTime getOpenedAt() { return openedAt; }

    public InventoryStatusEnum getStatus() { return status; }

    public void setStatus(InventoryStatusEnum status) { this.status = status; }

    public int getSystemQuantity() { return systemQuantity; }

    public int getCountedQuantity() { return countedQuantity; }

    public String getJustification() { return justification; }

    public UserEntity getCountedBy() { return countedBy; }

    public UserEntity getDecidedBy() { return decidedBy; }

    public void setDecidedBy(UserEntity decidedBy) { this.decidedBy = decidedBy; }

    public void setCount(int systemQuantity, int countedQuantity, String justification, UserEntity countedBy) {
        this.systemQuantity = systemQuantity;
        this.countedQuantity = countedQuantity;
        this.justification = justification;
        this.countedBy = countedBy;
    }

    @Override
    public String toString() {
        return "#" + id + " " + status + " " + item.getName()
                + (countedBy != null ? " sistema=" + systemQuantity + " contado=" + countedQuantity
                + " por " + countedBy.getEmail() : " aberta por " + openedBy.getEmail())
                + (justification != null ? " \"" + justification + "\"" : "")
                + (decidedBy != null ? " decidido por " + decidedBy.getEmail() : "");
    }
}
