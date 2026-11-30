package almoxarifado.model;

import java.time.LocalDate;

/** Empréstimo de um bem patrimonial. Ativo enquanto returnedAt == null. */
public class LoanEntity {
    private final long id;
    private final AssetEntity asset;
    private final UserEntity user;
    private final UserEntity lentBy;
    private final LocalDate lentAt;
    private final LocalDate dueDate;
    private LocalDate returnedAt;

    public LoanEntity(long id, AssetEntity asset, UserEntity user, UserEntity lentBy, LocalDate lentAt,
                      LocalDate dueDate) {
        this.id = id;
        this.asset = asset;
        this.user = user;
        this.lentBy = lentBy;
        this.lentAt = lentAt;
        this.dueDate = dueDate;
    }

    public long getId() { return id; }

    public AssetEntity getAsset() { return asset; }

    public UserEntity getUser() { return user; }

    public UserEntity getLentBy() { return lentBy; }

    public LocalDate getLentAt() { return lentAt; }

    public LocalDate getDueDate() { return dueDate; }

    public LocalDate getReturnedAt() { return returnedAt; }

    public void setReturnedAt(LocalDate returnedAt) { this.returnedAt = returnedAt; }

    public boolean isActive() { return returnedAt == null; }

    public boolean isOverdue(LocalDate today) { return isActive() && dueDate.isBefore(today); }

    public boolean wasReturnedLate() { return returnedAt != null && returnedAt.isAfter(dueDate); }

    @Override
    public String toString() {
        return "#" + id + " " + asset.getName() + " [tombamento " + asset.getTag() + "] para " + user.getEmail()
                + " de " + lentAt + " até " + dueDate
                + (returnedAt == null ? " (ativo)" : " devolvido em " + returnedAt + (wasReturnedLate() ? " com atraso" : ""));
    }
}
