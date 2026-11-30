package almoxarifado.service;

import almoxarifado.model.ItemEntity;
import almoxarifado.model.RecordEntity;
import almoxarifado.model.RecordOperationEnum;
import almoxarifado.model.UserEntity;

import java.time.LocalDate;

/**
 * Operações de estoque que sempre geram um registro e atualizam o último registro do item. Assim vale, para todo
 * item: quantidade == Σ CADASTRO + Σ AJUSTE_ENTRADA − Σ CONSUMO − Σ EXCLUSAO − Σ AJUSTE_SAIDA.
 */
public class OperationService {
    private final ItemService itemService;
    private final RecordService recordService;

    public OperationService(ItemService itemService, RecordService recordService) {
        this.itemService = itemService;
        this.recordService = recordService;
    }

    /** Consome unidades livres. Registro gerado fica em item.getLastRecord(). @return true se houve aviso de estoque baixo. */
    public boolean toConsume(UserEntity user, long itemId, int quantity) {
        return consume(user, itemId, quantity, false);
    }

    /** Consome unidades reservadas por uma solicitação. */
    public boolean toConsumeReserved(UserEntity user, long itemId, int quantity) {
        return consume(user, itemId, quantity, true);
    }

    public RecordEntity toRegister(String name, int quantity, int minimumStockLevel, String type, Long assetCode,
                                   long unitCostCents, LocalDate expiresAt, UserEntity user) {
        ItemEntity item = itemService.createItem(name, quantity, minimumStockLevel, type, assetCode, unitCostCents,
                expiresAt, user);
        return save(user, item, quantity, RecordOperationEnum.CADASTRO);
    }

    /** Exclusão lógica: zera a quantidade e torna o item indisponível, mantendo o histórico. */
    public RecordEntity toDelete(long itemId, UserEntity user) {
        ItemEntity item = itemService.findById(itemId);
        int removed = item.removeAll();
        return save(user, item, removed, RecordOperationEnum.EXCLUSAO);
    }

    /** Ajusta o item (com inventário aberto) para counted. @return o registro, ou null se não havia diferença. */
    public RecordEntity toAdjust(ItemEntity item, int counted, UserEntity user) {
        int difference = counted - item.getQuantity();
        item.adjustTo(counted);
        if (difference == 0) {
            return null;
        }
        return save(user, item, Math.abs(difference),
                difference > 0 ? RecordOperationEnum.AJUSTE_ENTRADA : RecordOperationEnum.AJUSTE_SAIDA);
    }

    private boolean consume(UserEntity user, long itemId, int quantity, boolean fromReservation) {
        boolean lowStockAlert = itemService.deleteOrConsumeItem(itemId, quantity, fromReservation);
        save(user, itemService.findById(itemId), quantity, RecordOperationEnum.CONSUMO);
        return lowStockAlert;
    }

    private RecordEntity save(UserEntity user, ItemEntity item, int quantity, RecordOperationEnum operation) {
        RecordEntity record = recordService.save(user, item, quantity, operation);
        itemService.setLastRecord(item, record);
        return record;
    }
}
