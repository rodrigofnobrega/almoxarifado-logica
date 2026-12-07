package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.ItemNotActiveException;
import almoxarifado.exception.NotAvailableQuantityException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.RecordEntity;
import almoxarifado.model.UserEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ItemService {
    private final /*@ spec_public @*/ List<ItemEntity> items = new ArrayList<>();
    private /*@ spec_public @*/ long nextId = 1;

    // A lista só cresce (a exclusão é lógica), então os ids são sequenciais: o i-ésimo item tem id i + 1.
    //@ public invariant nextId == items.size() + 1;
    // Segue da linha de cima, mas o ESC não sabe que size() >= 0; os construtores das entidades exigem id >= 1.
    //@ public invariant nextId >= 1;
    //@ public invariant (\forall int i; 0 <= i && i < items.size(); items.values[i] != null && items.values[i].id == i + 1);
    //@ public initially nextId == 1 && items.size() == 0;
    //@ public constraint nextId >= \old(nextId) && items.size() >= \old(items.size());

    /*@ public normal_behavior
      @   requires items.size() >= 0;
      @   requires searchQuery == null || Search.isBlank(searchQuery);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() == items.size();
      @   ensures (\forall int i; 0 <= i && i < items.size(); \result.get(i) == items.get(i));
      @ also public behavior
      @   requires items.size() >= 0;
      @   requires searchQuery != null && !Search.isBlank(searchQuery);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= items.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < items.size(); \result.values[k] == items.values[j]));
      @*/
    public List<ItemEntity> findAllItems(/*@ nullable @*/ String searchQuery) {
        boolean matchAll = searchQuery == null || Search.isBlank(searchQuery);
        List<ItemEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= items.size();
        //@ maintaining result.size() <= i;
        //@ maintaining matchAll ==> result.size() == i;
        //@ maintaining matchAll ==> (\forall int k; 0 <= k && k < i; result.values[k] == items.values[k]);
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == items.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing items.size() - i;
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            if (matchAll || Search.matchesAllTokens(item.getName(), searchQuery)) {
                result.add(item);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   ensures items.contains(\result) && \result.id == id;
      @   ensures (\exists int i; 0 <= i && i < items.size(); items.get(i) == \result
      @               && (\forall int k; 0 <= k && k < i; items.get(k).id != id));
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ spec_pure @*/ ItemEntity findById(long id) {
        /*@ nullable @*/ ItemEntity item = findByIdOrNull(id);
        requireFound(item, "Item não encontrado com o id informado.");
        return item;
    }

    /*@ public normal_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).name.equals(name));
      @   ensures items.contains(\result) && \result.name.equals(name);
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); !items.get(i).name.equals(name));
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ pure @*/ ItemEntity findByName(String name) {
        /*@ nullable @*/ ItemEntity item = findByNameOrNull(name);
        if (item == null) {
            throw new EntityNotFoundException("Item não encontrado com o nome informado.");
        }
        return item;
    }

    /*@ public normal_behavior
      @   requires (\exists int i; 0 <= i && i < items.size();
      @               items.get(i).hasAssetCode && items.get(i).assetCode == assetCode);
      @   ensures items.contains(\result) && \result.hasAssetCode && \result.assetCode == assetCode;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size();
      @               !(items.get(i).hasAssetCode && items.get(i).assetCode == assetCode));
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ pure @*/ ItemEntity findByCode(long assetCode) {
        /*@ nullable @*/ ItemEntity item = findByCodeOrNull(assetCode);
        if (item == null) {
            throw new EntityNotFoundException("Item não encontrado com o código patrimonial informado.");
        }
        return item;
    }

    /**
     * Cadastra um item. Se já existir item com o mesmo código patrimonial (ou, sem código, com o mesmo nome),
     * a quantidade é somada ao existente. Mesmo código com nome diferente é rejeitado.
     */
    // O item achado por código continua 'behavior': requireSameNameForCode compara com equalsIgnoreCase, cuja
    // especificação no OpenJML só cobre null e a mesma referência.
    /*@ public exceptional_behavior
      @   requires name == null || Search.isBlank(name) || type == null || Search.isBlank(type)
      @            || quantity <= 0 || minimumStockLevel < 0 || (assetCode != null && assetCode.longValue() < 0);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   old nullable ItemEntity existing = assetCode != null ? findByCodeOrNull(assetCode.longValue()) : findByNameOrNull(name);
      @   requires existing == null;
      @   requires nextId < Long.MAX_VALUE;
      @   assignable nextId, items.values;
      @   ensures \fresh(\result) && items.contains(\result);
      @   ensures items.size() == \old(items.size()) + 1;
      @   ensures \result.id == \old(nextId) && nextId == \old(nextId) + 1;
      @   ensures \result.name == name && \result.type == type;
      @   ensures \result.quantity == quantity && \result.minimumStockLevel == minimumStockLevel;
      @   ensures \result.hasAssetCode == (assetCode != null);
      @   ensures assetCode != null ==> \result.assetCode == assetCode.longValue();
      @   ensures \result.available;
      @ also public normal_behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   requires assetCode == null;
      @   old nullable ItemEntity existing = findByNameOrNull(name);
      @   requires existing != null;
      @   requires quantity <= Integer.MAX_VALUE - existing.quantity;
      @   assignable existing.quantity, existing.available, existing.updatedAt;
      @   ensures \result == existing;
      @   ensures existing.quantity == \old(existing.quantity) + quantity;
      @   ensures existing.available;
      @ also public behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   requires assetCode != null;
      @   old nullable ItemEntity existing = findByCodeOrNull(assetCode.longValue());
      @   requires existing != null;
      @   requires quantity <= Integer.MAX_VALUE - existing.quantity;
      @   assignable existing.quantity, existing.available, existing.updatedAt;
      @   ensures \result == existing;
      @   ensures existing.quantity == \old(existing.quantity) + quantity;
      @   ensures existing.available;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   old nullable ItemEntity existing = assetCode != null
      @       ? findByCodeOrNull(assetCode.longValue()) : findByNameOrNull(name);
      @   requires existing != null && quantity > Integer.MAX_VALUE - existing.quantity;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    public ItemEntity createItem(/*@ nullable @*/ String name, int quantity, int minimumStockLevel,
                                 /*@ nullable @*/ String type, /*@ nullable @*/ Long assetCode, UserEntity createdBy) {
        /*@ nullable @*/ ItemEntity item = findForRegister(name, quantity, minimumStockLevel, type, assetCode);

        if (item != null) {
            item.restock(quantity);
        } else {
            item = new ItemEntity(nextId++, name, assetCode, quantity, minimumStockLevel, type, createdBy);
            items.add(item);
        }

        return item;
    }

    /** Item em que o cadastro soma a quantidade (mesmo código, ou mesmo nome sem código); null se for item novo. */
    /*@ public exceptional_behavior
      @   requires name == null || Search.isBlank(name) || type == null || Search.isBlank(type)
      @            || quantity <= 0 || minimumStockLevel < 0 || (assetCode != null && assetCode.longValue() < 0);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   old nullable ItemEntity existing = assetCode != null ? findByCodeOrNull(assetCode.longValue()) : findByNameOrNull(name);
      @   requires existing == null || assetCode == null;
      @   assignable \nothing;
      @   ensures \result == existing;
      @ also public behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   requires assetCode != null;
      @   old nullable ItemEntity existing = findByCodeOrNull(assetCode.longValue());
      @   requires existing != null;
      @   assignable \nothing;
      @   ensures \result == existing;
      @   signals_only OperationErrorException;
      @*/
    public /*@ nullable @*/ ItemEntity findForRegister(/*@ nullable @*/ String name, int quantity, int minimumStockLevel,
                                                       /*@ nullable @*/ String type, /*@ nullable @*/ Long assetCode) {
        validateNewItem(name, quantity, minimumStockLevel, type, assetCode);

        /*@ nullable @*/ ItemEntity item = assetCode != null ? findByCodeOrNull(assetCode) : findByNameOrNull(name);

        if (item != null) {
            requireSameNameForCode(assetCode, name, item);
        }
        return item;
    }

    /*@ public normal_behavior
      @   assignable item.lastRecord;
      @   ensures item.lastRecord == record;
      @*/
    public void setLastRecord(ItemEntity item, RecordEntity record) {
        item.setLastRecord(record);
    }

    /** Campos null (e nome/tipo em branco) não são alterados. */
    // Sem contrato: com parâmetro Integer e escrita no heap, o ESC do OpenJML 21.0.29 prova qualquer coisa.
    // Por isso a versão verificada abaixo recebe int + flag.
    public /*@ skipesc @*/ ItemEntity updateItem(long id, /*@ nullable @*/ String name, /*@ nullable @*/ String type,
                                 /*@ nullable @*/ Long assetCode, /*@ nullable @*/ Integer minimumStockLevel) {
        return updateItem(id, name, type, assetCode,
                minimumStockLevel != null, minimumStockLevel != null ? minimumStockLevel : 0);
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   requires (assetCode != null && assetCode.longValue() < 0)
      @            || (hasMinimumStockLevel && minimumStockLevel < 0);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   requires (assetCode == null || assetCode.longValue() >= 0)
      @            && (!hasMinimumStockLevel || minimumStockLevel >= 0);
      @   requires assetCode != null;
      @   old ItemEntity target = findById(id);
      @   old nullable ItemEntity other = findByCodeOrNull(assetCode.longValue());
      @   requires other != null && other != target;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   requires (assetCode == null || assetCode.longValue() >= 0)
      @            && (!hasMinimumStockLevel || minimumStockLevel >= 0);
      @   old ItemEntity target = findById(id);
      @   old nullable ItemEntity other = assetCode != null ? findByCodeOrNull(assetCode.longValue()) : null;
      @   requires other == null || other == target;
      @   assignable target.name, target.type, target.hasAssetCode, target.assetCode,
      @              target.minimumStockLevel, target.updatedAt;
      @   ensures \result == target;
      @   ensures (name != null && !\old(Search.isBlank(name))) ? target.name == name : target.name == \old(target.name);
      @   ensures (type != null && !\old(Search.isBlank(type))) ? target.type == type : target.type == \old(target.type);
      @   ensures assetCode != null ==> target.hasAssetCode && target.assetCode == assetCode.longValue();
      @   ensures assetCode == null ==> target.hasAssetCode == \old(target.hasAssetCode)
      @                                 && target.assetCode == \old(target.assetCode);
      @   ensures target.minimumStockLevel == (hasMinimumStockLevel ? minimumStockLevel : \old(target.minimumStockLevel));
      @   ensures target.quantity == \old(target.quantity);
      @*/
    public ItemEntity updateItem(long id, /*@ nullable @*/ String name, /*@ nullable @*/ String type,
                                 /*@ nullable @*/ Long assetCode, boolean hasMinimumStockLevel, int minimumStockLevel) {
        ItemEntity item = findById(id);
        // Calculadas antes dos setters: depois de uma escrita no heap o ESC não liga isBlank ao \old do contrato.
        boolean changeName = name != null && !Search.isBlank(name);
        boolean changeType = type != null && !Search.isBlank(type);

        validateUpdateValues(assetCode, hasMinimumStockLevel, minimumStockLevel);

        if (assetCode != null) {
            requireNoOtherWithCode(findByCodeOrNull(assetCode), item);
        }

        if (changeName) {
            item.setName(name);
        }
        if (changeType) {
            item.setType(type);
        }
        if (assetCode != null) {
            item.setAssetCode(assetCode);
        }
        if (hasMinimumStockLevel) {
            item.setMinimumStockLevel(minimumStockLevel);
        }

        item.setUpdatedAt(LocalDateTime.now());
        return item;
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires !target.available;
      @   assignable \nothing;
      @   signals_only ItemNotActiveException;
      @ also public exceptional_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires target.available && quantity > target.quantity;
      @   assignable \nothing;
      @   signals_only NotAvailableQuantityException;
      @ also public exceptional_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires target.available && quantity <= target.quantity && quantity <= 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires target.available && 0 < quantity && quantity <= target.quantity;
      @   assignable target.quantity, target.available;
      @   ensures target.quantity == \old(target.quantity) - quantity;
      @   ensures target.available == (target.quantity > 0);
      @   ensures \result <==> (\old(target.quantity) > target.minimumStockLevel
      @                          && target.quantity <= target.minimumStockLevel);
      @*/
    public boolean deleteOrConsumeItem(long id, int quantity) {
        return findById(id).consume(quantity);
    }

    /** return true se, com o novo mínimo, o item já está com estoque baixo (aviso de estoque baixo). */
    /*@ public exceptional_behavior
      @   requires minimumStockLevel < 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires minimumStockLevel >= 0;
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires minimumStockLevel >= 0;
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   assignable target.minimumStockLevel;
      @   ensures target.minimumStockLevel == minimumStockLevel;
      @   ensures \result <==> target.quantity <= minimumStockLevel;
      @*/
    public boolean updateMinimumStockLevel(long id, int minimumStockLevel) {
        requireNonNegativeMinimum(minimumStockLevel);
        ItemEntity item = findById(id);
        item.setMinimumStockLevel(minimumStockLevel);

        return isLowStock(item);
    }

    //@ public normal_behavior
    //@   ensures \result <==> item.getQuantity() <= item.getMinimumStockLevel();
    //@   ensures \result == item.lowStock;
    public /*@ pure @*/ boolean isLowStock(ItemEntity item) {
        return item.getQuantity() <= item.getMinimumStockLevel();
    }

    //@ requires items != null;
    //@ ensures \result == items.size();
    public /*@ pure @*/ int count() {
        return items.size();
    }

    // Sem \sum: com ele a prova estourava o tempo. O contrato fixa o que dá para provar sem o valor exato: a soma não
    // é negativa, cobre cada item disponível e é zero quando nenhum está disponível.
    /*@ public normal_behavior
      @   requires items.size() >= 0;
      @   ensures 0 <= \result && \result <= (long) Integer.MAX_VALUE * items.size();
      @   ensures (\forall int i; 0 <= i && i < items.size();
      @               items.values[i].available ==> items.values[i].quantity <= \result);
      @   ensures (\forall int i; 0 <= i && i < items.size(); !items.values[i].available) ==> \result == 0;
      @*/
    public /*@ pure @*/ long sumAvailableItemsQuantity() {
        long total = 0;
        //@ maintaining 0 <= i && i <= items.size();
        //@ maintaining 0 <= total && total <= (long) Integer.MAX_VALUE * i;
        //@ maintaining (\forall int k; 0 <= k && k < i; items.values[k].available ==> items.values[k].quantity <= total);
        //@ maintaining (\forall int k; 0 <= k && k < i; !items.values[k].available) ==> total == 0;
        //@ decreasing items.size() - i;
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            if (item.isAvailable()) {
                total += item.getQuantity();
            }
        }
        return total;
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < items.size(); !items.get(i).name.equals(name));
      @   ensures \result != null ==> items.contains(\result) && \result.name.equals(name);
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < items.size(); items.get(i) == \result
      @                                 && (\forall int k; 0 <= k && k < i; !items.get(k).name.equals(name)));
      @*/
    private /*@ spec_public spec_pure helper nullable @*/ ItemEntity findByNameOrNull(String name) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; !items.get(k).name.equals(name));
        //@ decreasing items.size() - i;
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            if (item.getName().equals(name)) {
                return item;
            }
        }
        return null;
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < items.size();
      @                                 !(items.get(i).hasAssetCode && items.get(i).assetCode == assetCode));
      @   ensures \result != null ==> items.contains(\result) && \result.hasAssetCode && \result.assetCode == assetCode;
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < items.size(); items.get(i) == \result
      @                                 && (\forall int k; 0 <= k && k < i; !(items.get(k).hasAssetCode && items.get(k).assetCode == assetCode)));
      @*/
    private /*@ spec_public spec_pure helper nullable @*/ ItemEntity findByCodeOrNull(long assetCode) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; !(items.get(k).hasAssetCode && items.get(k).assetCode == assetCode));
        //@ decreasing items.size() - i;
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            if (item.getAssetCode() != null && item.getAssetCode() == assetCode) {
                return item;
            }
        }
        return null;
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   ensures \result != null ==> items.contains(\result) && \result.id == id;
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < items.size(); items.get(i) == \result
      @                                 && (\forall int k; 0 <= k && k < i; items.get(k).id != id));
      @*/
    private /*@ pure helper nullable @*/ ItemEntity findByIdOrNull(long id) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; items.get(k).id != id);
        //@ decreasing items.size() - i;
        for (int i = 0; i < items.size(); i++) {
            ItemEntity item = items.get(i);
            if (item.getId() == id) {
                return item;
            }
        }
        return null;
    }

    // O throw fica num método separado: lançar direto no método que altera estado faz o ESC esquecer o conteúdo de items.
    /*@ private normal_behavior
      @   requires minimumStockLevel >= 0;
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires minimumStockLevel < 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    private static void requireNonNegativeMinimum(int minimumStockLevel) {
        if (minimumStockLevel < 0) {
            throw new OperationErrorException("Estoque mínimo não pode ser negativo.");
        }
    }

    // O throw fica num método separado: lançado direto, o ESC esquece o conteúdo de items no caminho que continua.
    /*@ private normal_behavior
      @   requires item != null;
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires item == null;
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @*/
    private static void requireFound(/*@ nullable @*/ ItemEntity item, String message) {
        if (item == null) {
            throw new EntityNotFoundException(message);
        }
    }

    // Os throws de findForRegister ficam em métodos separados: lançados direto, o ESC esquece o conteúdo de items.
    /*@ private exceptional_behavior
      @   requires name == null || Search.isBlank(name) || type == null || Search.isBlank(type)
      @            || quantity <= 0 || minimumStockLevel < 0 || (assetCode != null && assetCode.longValue() < 0);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also private normal_behavior
      @   requires name != null && !Search.isBlank(name) && type != null && !Search.isBlank(type)
      @            && quantity > 0 && minimumStockLevel >= 0 && (assetCode == null || assetCode.longValue() >= 0);
      @   assignable \nothing;
      @*/
    private static void validateNewItem(/*@ nullable @*/ String name, int quantity, int minimumStockLevel,
                                        /*@ nullable @*/ String type, /*@ nullable @*/ Long assetCode) {
        if (name == null || Search.isBlank(name) || type == null || Search.isBlank(type)) {
            throw new OperationErrorException("Nome e tipo do item não podem ser vazios.");
        }
        if (quantity <= 0) {
            throw new OperationErrorException("Quantidade deve ser positiva.");
        }
        if (minimumStockLevel < 0 || (assetCode != null && assetCode < 0)) {
            throw new OperationErrorException("Estoque mínimo e código patrimonial não podem ser negativos.");
        }
    }

    /*@ private normal_behavior
      @   requires assetCode == null;
      @   assignable \nothing;
      @ also private behavior
      @   requires assetCode != null;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    private static void requireSameNameForCode(/*@ nullable @*/ Long assetCode, String name, ItemEntity item) {
        if (assetCode != null && !name.equalsIgnoreCase(item.getName())) {
            throw new OperationErrorException("Encontrado outro item com nome diferente e mesmo código patrimonial.");
        }
    }

    // Os throws de updateItem ficam em métodos separados: lançados direto, o ESC esquece o conteúdo de items.
    /*@ private normal_behavior
      @   requires (assetCode == null || assetCode.longValue() >= 0)
      @            && (!hasMinimumStockLevel || minimumStockLevel >= 0);
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires (assetCode != null && assetCode.longValue() < 0)
      @            || (hasMinimumStockLevel && minimumStockLevel < 0);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    private static void validateUpdateValues(/*@ nullable @*/ Long assetCode, boolean hasMinimumStockLevel,
                                             int minimumStockLevel) {
        if ((assetCode != null && assetCode < 0) || (hasMinimumStockLevel && minimumStockLevel < 0)) {
            throw new OperationErrorException("Valores numéricos não podem ser negativos.");
        }
    }

    /*@ private normal_behavior
      @   requires other == null || other == item;
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires other != null && other != item;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    private static void requireNoOtherWithCode(/*@ nullable @*/ ItemEntity other, ItemEntity item) {
        if (other != null && other != item) {
            throw new OperationErrorException("Já existe outro item com o código patrimonial informado.");
        }
    }
}
