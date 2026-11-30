package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.ModifyStatusException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.exception.UnauthorizedAccessException;
import almoxarifado.model.InventoryCountEntity;
import almoxarifado.model.InventoryStatusEnum;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.UserEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventário: abrir a contagem congela o item; fechar aplica o ajuste. Divergência acima de TOLERANCE_PERCENT exige
 * justificativa e aprovação de um segundo administrador (diferente de quem contou).
 */
public class InventoryService {
    public static final int TOLERANCE_PERCENT = 10;

    private final List<InventoryCountEntity> counts = new ArrayList<>();
    private long nextId = 1;
    private final ItemService itemService;
    private final OperationService operationService;

    public InventoryService(ItemService itemService, OperationService operationService) {
        this.itemService = itemService;
        this.operationService = operationService;
    }

    public InventoryCountEntity open(long itemId, UserEntity admin) {
        ItemEntity item = itemService.findById(itemId);
        item.freeze();
        InventoryCountEntity count = new InventoryCountEntity(nextId++, item, admin);
        counts.add(count);
        return count;
    }

    /** @return true se o ajuste foi aplicado; false se ficou AGUARDANDO_APROVACAO. */
    public boolean close(long countId, int counted, String justification, UserEntity admin) {
        InventoryCountEntity count = findById(countId);
        requireStatus(count, InventoryStatusEnum.ABERTA);
        ItemEntity item = count.getItem();
        if (counted < 0) {
            throw new OperationErrorException("Contagem não pode ser negativa.");
        }
        if (counted < item.getReserved()) {
            throw new OperationErrorException("Contagem (" + counted + ") menor que o reservado (" + item.getReserved()
                    + "); recuse solicitações pendentes antes.");
        }
        boolean needsApproval = needsApproval(item.getQuantity(), counted);
        if (needsApproval && (justification == null || justification.isBlank())) {
            throw new OperationErrorException("Divergência acima de " + TOLERANCE_PERCENT + "%: informe uma justificativa.");
        }

        count.setCount(item.getQuantity(), counted, justification, admin);
        if (needsApproval) {
            count.setStatus(InventoryStatusEnum.AGUARDANDO_APROVACAO);
            return false;
        }
        apply(count, null);
        return true;
    }

    public void approve(long countId, UserEntity admin) {
        InventoryCountEntity count = findPendingApproval(countId, admin);
        apply(count, admin);
    }

    public void reject(long countId, UserEntity admin) {
        InventoryCountEntity count = findPendingApproval(countId, admin);
        count.getItem().unfreeze();
        count.setStatus(InventoryStatusEnum.REJEITADA);
        count.setDecidedBy(admin);
    }

    public List<InventoryCountEntity> findAll() {
        return new ArrayList<>(counts);
    }

    public InventoryCountEntity findById(long id) {
        for (InventoryCountEntity count : counts) {
            if (count.getId() == id) {
                return count;
            }
        }
        throw new EntityNotFoundException("Contagem não encontrada com id=" + id);
    }

    /** |contado − sistema| > TOLERANCE_PERCENT% do sistema. Em long para não estourar. */
    static boolean needsApproval(int systemQuantity, int counted) {
        long difference = Math.abs((long) counted - systemQuantity);
        return difference * 100 > (long) TOLERANCE_PERCENT * systemQuantity;
    }

    // Enquanto congelado o item não ganha reserva nem muda quantidade, então o ajuste ainda é válido aqui.
    private void apply(InventoryCountEntity count, UserEntity decidedBy) {
        operationService.toAdjust(count.getItem(), count.getCountedQuantity(), count.getCountedBy());
        count.getItem().unfreeze();
        count.setStatus(InventoryStatusEnum.CONCLUIDA);
        count.setDecidedBy(decidedBy);
    }

    private InventoryCountEntity findPendingApproval(long countId, UserEntity admin) {
        InventoryCountEntity count = findById(countId);
        requireStatus(count, InventoryStatusEnum.AGUARDANDO_APROVACAO);
        if (count.getCountedBy().getId() == admin.getId()) {
            throw new UnauthorizedAccessException("Quem fez a contagem não pode aprová-la ou rejeitá-la.");
        }
        return count;
    }

    private static void requireStatus(InventoryCountEntity count, InventoryStatusEnum expected) {
        if (count.getStatus() != expected) {
            throw new ModifyStatusException("Contagem está " + count.getStatus() + ", esperado " + expected + ".");
        }
    }
}
