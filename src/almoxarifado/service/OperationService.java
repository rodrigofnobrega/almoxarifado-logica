package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.RecordEntity;
import almoxarifado.model.RecordOperationEnum;
import almoxarifado.model.UserEntity;

/** Operações de estoque que sempre geram um registro e atualizam o último registro do item. */
public class OperationService {
    private final /*@ spec_public @*/ ItemService itemService;
    private final /*@ spec_public @*/ RecordService recordService;

    /*@ public normal_behavior
      @   ensures this.itemService == itemService && this.recordService == recordService;
      @*/
    public /*@ pure @*/ OperationService(ItemService itemService, RecordService recordService) {
        this.itemService = itemService;
        this.recordService = recordService;
    }

    /** Registro gerado fica em item.getLastRecord(). @return true se houve aviso de estoque baixo. */
    public boolean toConsume(UserEntity user, long itemId, int quantity) {
        boolean lowStockAlert = itemService.deleteOrConsumeItem(itemId, quantity);

        ItemEntity item = itemService.findById(itemId);
        RecordEntity record = recordService.save(user, item, quantity, RecordOperationEnum.CONSUMO);
        itemService.setLastRecord(item, record);

        return lowStockAlert;
    }

    public RecordEntity toRegister(String name, int quantity, int minimumStockLevel, String type, Long assetCode,
                                   UserEntity user) {
        ItemEntity item = itemService.createItem(name, quantity, minimumStockLevel, type, assetCode, user);
        RecordEntity record = recordService.save(user, item, quantity, RecordOperationEnum.CADASTRO);
        itemService.setLastRecord(item, record);

        return record;
    }

    /** Exclusão lógica: zera a quantidade e torna o item indisponível, mantendo o histórico. */
    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id != itemId);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
      @   requires recordService.nextId < Long.MAX_VALUE;
      @   old ItemEntity target = itemService.findById(itemId);
      @   assignable recordService.nextId, recordService.records.values,
      @              target.lastRecord, target.quantity, target.available;
      @   ensures \fresh(\result) && recordService.records.contains(\result);
      @   ensures recordService.records.size() == \old(recordService.records.size()) + 1;
      @   ensures \result.id == \old(recordService.nextId) && recordService.nextId == \old(recordService.nextId) + 1;
      @   ensures \result.item == target && \result.user == user;
      @   ensures \result.quantity == \old(target.quantity) && \result.operation == RecordOperationEnum.EXCLUSAO;
      @   ensures target.lastRecord == \result;
      @   ensures target.quantity == 0 && !target.available;
      @*/
    public RecordEntity toDelete(long itemId, UserEntity user) {
        ItemEntity item = itemService.findById(itemId);

        RecordEntity record = recordService.save(user, item, item.getQuantity(), RecordOperationEnum.EXCLUSAO);
        item.setLastRecord(record);

        item.setQuantity(0);
        item.setAvailable(false);

        return record;
    }
}
