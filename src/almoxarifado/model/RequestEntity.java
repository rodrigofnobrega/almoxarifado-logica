package almoxarifado.model;

import java.time.LocalDateTime;

public class RequestEntity {
    private final /*@ spec_public @*/ long id;
    private /*@ spec_public @*/ RequestStatusEnum status;
    private final String description;
    private final LocalDateTime createdAt;
    private /*@ spec_public @*/ LocalDateTime updatedAt;
    private final int quantity;
    private /*@ spec_public nullable @*/ String adminComment;
    private final /*@ spec_public @*/ UserEntity user;
    private final /*@ spec_public @*/ ItemEntity item;
    private /*@ spec_public nullable @*/ UserEntity decidedBy;

    public RequestEntity(long id, RequestStatusEnum status, String description, int quantity,
                         UserEntity user, ItemEntity item) {
        this.id = id;
        this.status = status;
        this.description = description;
        this.quantity = quantity;
        this.user = user;
        this.item = item;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    //@ public normal_behavior
    //@     ensures \result == id;
    public /*@ pure @*/ long getId() { return id; }

    //@ public normal_behavior
    //@     ensures \result == status;
    public /*@ pure @*/ RequestStatusEnum getStatus() { return status; }

    //@ public normal_behavior
    //@     assignable this.status;
    //@     ensures this.status == status;
    public void setStatus(RequestStatusEnum status) { this.status = status; }

    public String getDescription() { return description; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    //@ public normal_behavior
    //@     assignable this.updatedAt;
    //@     ensures this.updatedAt == updatedAt;
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public int getQuantity() { return quantity; }

    public String getAdminComment() { return adminComment; }

    //@ public normal_behavior
    //@     assignable this.adminComment;
    //@     ensures this.adminComment == adminComment;
    public void setAdminComment(/*@ nullable @*/ String adminComment) { this.adminComment = adminComment; }

    //@ public normal_behavior
    //@     ensures \result == user;
    public /*@ pure @*/ UserEntity getUser() { return user; }

    //@ public normal_behavior
    //@     ensures \result == item;
    public /*@ pure @*/ ItemEntity getItem() { return item; }

    public UserEntity getDecidedBy() { return decidedBy; }

    //@ public normal_behavior
    //@     assignable this.decidedBy;
    //@     ensures this.decidedBy == decidedBy;
    public void setDecidedBy(/*@ nullable @*/ UserEntity decidedBy) { this.decidedBy = decidedBy; }

    // Fora do ESC: o contrato herdado de Object.toString exige \result.chars == modelString, que nenhuma
    // sobrescrita consegue provar (falha até com return "x").
    @Override
    public /*@ skipesc @*/ String toString() {
        return "#" + id + " " + status + " " + quantity + "x " + item.getName()
                + " por " + user.getEmail() + " \"" + description + "\""
                + (adminComment != null ? " comentário: \"" + adminComment + "\"" : "")
                + (decidedBy != null ? " decidido por " + decidedBy.getEmail() : "");
    }
}
