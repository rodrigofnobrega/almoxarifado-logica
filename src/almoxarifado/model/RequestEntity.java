package almoxarifado.model;

import almoxarifado.exception.ModifyStatusException;

import java.time.LocalDateTime;

public class RequestEntity implements Identifiable {
    private final /*@ spec_public @*/ long id; //@ in identifier;
    //@ public represents identifier = id;
    private /*@ spec_public @*/ RequestStatusEnum status;
    private final /*@ spec_public @*/ String description;
    private final /*@ spec_public @*/ LocalDateTime createdAt;
    private /*@ spec_public @*/ LocalDateTime updatedAt;
    private final /*@ spec_public @*/ int quantity;
    private /*@ spec_public nullable @*/ String adminComment;
    private final /*@ spec_public @*/ UserEntity user;
    private final /*@ spec_public @*/ ItemEntity item;
    private /*@ spec_public nullable @*/ UserEntity decidedBy;

    //@ public invariant quantity > 0;
    //@ public initially status == RequestStatusEnum.PENDENTE && adminComment == null && decidedBy == null;
    //@ public constraint \old(status) != RequestStatusEnum.PENDENTE ==> status == \old(status);

    /*@ public normal_behavior
      @   requires id >= 1;
      @   requires quantity > 0;
      @   requires status == RequestStatusEnum.PENDENTE;
      @   ensures this.id == id && this.status == status && this.description == description;
      @   ensures this.quantity == quantity && this.user == user && this.item == item;
      @   ensures this.adminComment == null && this.decidedBy == null;
      @*/
    public /*@ pure @*/ RequestEntity(long id, RequestStatusEnum status, String description, int quantity,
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

    @Override
    public /*@ pure @*/ long getId() { return id; }

    //@ public normal_behavior
    //@     ensures \result == status;
    public /*@ pure @*/ RequestStatusEnum getStatus() { return status; }

    /*@ public normal_behavior
      @   requires this.status == RequestStatusEnum.PENDENTE || this.status == status;
      @   assignable this.status;
      @   ensures this.status == status;
      @ also public exceptional_behavior
      @   requires this.status != RequestStatusEnum.PENDENTE && this.status != status;
      @   assignable \nothing;
      @   signals_only ModifyStatusException;
      @*/
    public void setStatus(RequestStatusEnum status) {
        if (this.status != status) {
            validateStatus(status);
            this.status = status;
        }
    }

    //@ public normal_behavior
    //@     ensures \result == description;
    public /*@ pure @*/ String getDescription() { return description; }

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
    //@     ensures \result == quantity;
    public /*@ pure @*/ int getQuantity() { return quantity; }

    //@ public normal_behavior
    //@     ensures \result == adminComment;
    public /*@ pure nullable @*/String getAdminComment() { return adminComment; }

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

    //@ public normal_behavior
    //@     ensures \result == decidedBy;
    public /*@ pure nullable @*/ UserEntity getDecidedBy() { return decidedBy; }

    //@ public normal_behavior
    //@     assignable this.decidedBy;
    //@     ensures this.decidedBy == decidedBy;
    public void setDecidedBy(/*@ nullable @*/ UserEntity decidedBy) { this.decidedBy = decidedBy; }

    // Alteração de status fica na entidade: com 'assignable this.campo' o ESC aplica o frame em quem chama; com
    // 'assignable request.campo' (solicitação recebida como parâmetro) o chamador fica inviável.
    /*@ public exceptional_behavior
      @   requires this.status == status || this.status != RequestStatusEnum.PENDENTE;
      @   assignable \nothing;
      @   signals_only ModifyStatusException;
      @ also public normal_behavior
      @   requires this.status != status && this.status == RequestStatusEnum.PENDENTE;
      @   assignable this.status, this.adminComment, this.updatedAt, this.decidedBy;
      @   ensures this.status == status && this.adminComment == adminComment && this.decidedBy == decidedBy;
      @*/
    public void update(RequestStatusEnum status, /*@ nullable @*/ String adminComment,
                       /*@ nullable @*/ UserEntity decidedBy) {
        validateStatus(status);
        //@ assert this.status == RequestStatusEnum.PENDENTE && this.status != status;

        this.status = status;
        setAdminComment(adminComment);
        setUpdatedAt(LocalDateTime.now());
        setDecidedBy(decidedBy);
    }

    /** Só é possível mudar o status de uma solicitação PENDENTE. */
    /*@ public exceptional_behavior
      @   requires this.status == status || this.status != RequestStatusEnum.PENDENTE;
      @   assignable \nothing;
      @   signals_only ModifyStatusException;
      @ also public normal_behavior
      @   requires this.status != status && this.status == RequestStatusEnum.PENDENTE;
      @   assignable \nothing;
      @*/
    public void validateStatus(RequestStatusEnum status) {
        if (this.status == status) {
            throw new ModifyStatusException("Solicitação já foi " + status.toString().toLowerCase() + " anteriormente");
        }
        if (this.status != RequestStatusEnum.PENDENTE) {
            throw new ModifyStatusException("Não é possível alterar o status de uma solicitação que não está pendente");
        }
    }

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
