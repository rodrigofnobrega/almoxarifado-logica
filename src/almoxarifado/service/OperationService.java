package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.ItemNotActiveException;
import almoxarifado.exception.NotAvailableQuantityException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.exception.UnauthorizedAccessException;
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
    /*@ public exceptional_behavior
      @   requires !user.isAdmin();
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also public exceptional_behavior
      @   requires user.isAdmin();
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id != itemId);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires user.isAdmin();
      @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
      @   old ItemEntity target = itemService.findById(itemId);
      @   requires !target.available;
      @   assignable \nothing;
      @   signals_only ItemNotActiveException;
      @ also public exceptional_behavior
      @   requires user.isAdmin();
      @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
      @   old ItemEntity target = itemService.findById(itemId);
      @   requires target.available && quantity > target.quantity;
      @   assignable \nothing;
      @   signals_only NotAvailableQuantityException;
      @ also public exceptional_behavior
      @   requires user.isAdmin();
      @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
      @   old ItemEntity target = itemService.findById(itemId);
      @   requires target.available && quantity <= target.quantity && quantity <= 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires user.isAdmin();
      @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
      @   old ItemEntity target = itemService.findById(itemId);
      @   requires target.available && 0 < quantity && quantity <= target.quantity;
      @   requires recordService.nextId < Long.MAX_VALUE;
      @   assignable target.quantity, target.available, target.lastRecord,
      @              recordService.nextId, recordService.records.values;
      @   ensures target.quantity == \old(target.quantity) - quantity;
      @   ensures target.available == (target.quantity > 0);
      @   ensures \result <==> (\old(target.quantity) > target.minimumStockLevel
      @                          && target.quantity <= target.minimumStockLevel);
      @   ensures \fresh(target.lastRecord) && recordService.records.contains(target.lastRecord);
      @   ensures recordService.records.size() == \old(recordService.records.size()) + 1;
      @   ensures target.lastRecord.item == target && target.lastRecord.user == user;
      @   ensures target.lastRecord.quantity == quantity
      @           && target.lastRecord.operation == RecordOperationEnum.CONSUMO;
      @*/
    public boolean toConsume(UserEntity user, long itemId, int quantity) {
        RequestService.requireAdmin(user);
        return consumeItem(user, itemService.findById(itemId), quantity);
    }

    /*@ exceptional_behavior
    @   requires !target.available;
    @   assignable \nothing;
    @   signals_only ItemNotActiveException;
    @ also exceptional_behavior
    @   requires target.available && quantity > target.quantity;
    @   assignable \nothing;
    @   signals_only NotAvailableQuantityException;
    @ also exceptional_behavior
    @   requires target.available && quantity <= target.quantity && quantity <= 0;
    @   assignable \nothing;
    @   signals_only OperationErrorException;
    @ also normal_behavior
    @   requires target.available && 0 < quantity && quantity <= target.quantity;
    @   requires recordService.nextId < Long.MAX_VALUE;
    @   assignable target.quantity, target.available, target.lastRecord,
    @              recordService.nextId, recordService.records.values;
    @   ensures target.quantity == \old(target.quantity) - quantity;
    @   ensures target.available == (target.quantity > 0);
    @   ensures \result <==> (\old(target.quantity) > target.minimumStockLevel
    @                          && target.quantity <= target.minimumStockLevel);
    @   ensures \fresh(target.lastRecord) && recordService.records.contains(target.lastRecord);
    @   ensures recordService.records.size() == \old(recordService.records.size()) + 1;
    @   ensures target.lastRecord.item == target && target.lastRecord.user == user;
    @   ensures target.lastRecord.quantity == quantity
    @           && target.lastRecord.operation == RecordOperationEnum.CONSUMO;
    @*/
    /*@ inline final @*/ boolean consumeItem(UserEntity user, ItemEntity target, int quantity) {
        boolean lowStockAlert = target.consume(quantity);
        RecordEntity record = recordService.save(user, target, quantity, RecordOperationEnum.CONSUMO);
        target.setLastRecord(record);
        return lowStockAlert;
    }

    // O item achado por código continua 'behavior' (ver ItemService.createItem).
    /*@ public exceptional_behavior
      @   requires !user.isAdmin();
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also public exceptional_behavior
      @   requires user.isAdmin();
      @   requires name == null || Search.isBlank(name) || type == null || Search.isBlank(type)
      @            || quantity <= 0 || minimumStockLevel < 0 || (assetCode != null && assetCode.longValue() < 0);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires user.isAdmin();
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   old nullable ItemEntity existing = assetCode != null ? itemService.findByCodeOrNull(assetCode.longValue())
      @                                                        : itemService.findByNameOrNull(name);
      @   requires existing == null;
      @   requires itemService.nextId < Long.MAX_VALUE && recordService.nextId < Long.MAX_VALUE;
      @   requires (Object) itemService.items != recordService.records;
      @   assignable itemService.nextId, itemService.items.values, recordService.nextId, recordService.records.values;
      @   ensures \fresh(\result) && recordService.records.contains(\result);
      @   ensures recordService.records.size() == \old(recordService.records.size()) + 1;
      @   ensures \fresh(\result.item) && itemService.items.contains(\result.item);
      @   ensures \result.item.quantity == quantity && \result.item.lastRecord == \result;
      @   ensures \result.user == user && \result.quantity == quantity
      @           && \result.operation == RecordOperationEnum.CADASTRO;
      @ also public normal_behavior
      @   requires user.isAdmin();
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   requires assetCode == null;
      @   old nullable ItemEntity existing = itemService.findByNameOrNull(name);
      @   requires existing != null;
      @   requires quantity <= Integer.MAX_VALUE - existing.quantity;
      @   requires recordService.nextId < Long.MAX_VALUE;
      @   assignable existing.quantity, existing.available, existing.updatedAt, existing.lastRecord,
      @              recordService.nextId, recordService.records.values;
      @   ensures \fresh(\result) && recordService.records.contains(\result);
      @   ensures recordService.records.size() == \old(recordService.records.size()) + 1;
      @   ensures \result.item == existing && existing.lastRecord == \result;
      @   ensures existing.quantity == \old(existing.quantity) + quantity && existing.available;
      @   ensures \result.user == user && \result.quantity == quantity
      @           && \result.operation == RecordOperationEnum.CADASTRO;
      @ also public behavior
      @   requires user.isAdmin();
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   requires assetCode != null;
      @   old nullable ItemEntity existing = itemService.findByCodeOrNull(assetCode.longValue());
      @   requires existing != null;
      @   requires quantity <= Integer.MAX_VALUE - existing.quantity;
      @   requires recordService.nextId < Long.MAX_VALUE;
      @   assignable existing.quantity, existing.available, existing.updatedAt, existing.lastRecord,
      @              recordService.nextId, recordService.records.values;
      @   ensures \fresh(\result) && recordService.records.contains(\result);
      @   ensures recordService.records.size() == \old(recordService.records.size()) + 1;
      @   ensures \result.item == existing && existing.lastRecord == \result;
      @   ensures existing.quantity == \old(existing.quantity) + quantity && existing.available;
      @   ensures \result.user == user && \result.quantity == quantity
      @           && \result.operation == RecordOperationEnum.CADASTRO;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires user.isAdmin();
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   old nullable ItemEntity existing = assetCode != null
      @       ? itemService.findByCodeOrNull(assetCode.longValue())
      @       : itemService.findByNameOrNull(name);
      @   requires existing != null;
      @   requires quantity > Integer.MAX_VALUE - existing.quantity;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    public RecordEntity toRegister(/*@ nullable @*/ String name, int quantity, int minimumStockLevel,
                                   /*@ nullable @*/ String type, /*@ nullable @*/ Long assetCode, UserEntity user) {
        RequestService.requireAdmin(user);
        // O item existente é alterado pela entidade: o ESC não aplica no chamador o frame de createItem sobre ele
        // (campos do item buscado) e o resto do método ficava inviável.
        /*@ nullable @*/ ItemEntity item = itemService.findForRegister(name, quantity, minimumStockLevel, type, assetCode);
        if (item != null) {
            item.restock(quantity);
        } else {
            item = itemService.createItem(name, quantity, minimumStockLevel, type, assetCode, user);
        }

        RecordEntity record = recordService.save(user, item, quantity, RecordOperationEnum.CADASTRO);
        item.setLastRecord(record);

        return record;
    }

    /** Exclusão lógica: zera a quantidade e torna o item indisponível, mantendo o histórico. */
    /*@ public exceptional_behavior
    @   requires !user.isAdmin();
    @   assignable \nothing;
    @   signals_only UnauthorizedAccessException;
    @ also public exceptional_behavior
    @   requires user.isAdmin();
    @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id != itemId);
    @   assignable \nothing;
    @   signals_only EntityNotFoundException;
    @ also public exceptional_behavior
    @   requires user.isAdmin();
    @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
    @   old ItemEntity target = itemService.findById(itemId);
    @   requires !target.available;
    @   assignable \nothing;
    @   signals_only ItemNotActiveException;
    @ also public normal_behavior
    @   requires user.isAdmin();
    @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
    @   requires recordService.nextId < Long.MAX_VALUE;
    @   old ItemEntity target = itemService.findById(itemId);
    @   requires target.available;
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
        RequestService.requireAdmin(user);
        ItemEntity item = itemService.findById(itemId);
        if (!item.isAvailable()) {
            throw new ItemNotActiveException();
        }

        RecordEntity record = recordService.save(
                user, item, item.getQuantity(), RecordOperationEnum.EXCLUSAO);
        item.setLastRecord(record);
        item.setQuantity(0);
        return record;
    }
}
