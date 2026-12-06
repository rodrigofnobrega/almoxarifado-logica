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
    private long nextId = 1;

    public List<ItemEntity> findAllItems(String searchQuery) {
        List<ItemEntity> result = new ArrayList<>();
        for (ItemEntity item : items) {
            if (Search.matchesAllTokens(item.getName(), searchQuery)) {
                result.add(item);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   ensures items.contains(\result) && \result.id == id;
      @   ensures (\exists int i; 0 <= i && i < items.size(); items.get(i) == \result
      @               && (\forall int k; 0 <= k && k < i; items.get(k).id != id));
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ spec_pure @*/ ItemEntity findById(long id) {
        /*@ nullable @*/ ItemEntity item = findByIdOrNull(id);
        requireFound(item, "Item não encontrado com o id informado.");
        return item;
    }

    /*@ public normal_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).name.equals(name));
      @   ensures items.contains(\result) && \result.name.equals(name);
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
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
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < items.size();
      @               items.get(i).hasAssetCode && items.get(i).assetCode == assetCode);
      @   ensures items.contains(\result) && \result.hasAssetCode && \result.assetCode == assetCode;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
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
    public ItemEntity createItem(String name, int quantity, int minimumStockLevel, String type, Long assetCode,
                                 UserEntity createdBy) {
        if (name == null || name.isBlank() || type == null || type.isBlank()) {
            throw new OperationErrorException("Nome e tipo do item não podem ser vazios.");
        }
        if (quantity <= 0) {
            throw new OperationErrorException("Quantidade deve ser positiva.");
        }
        if (minimumStockLevel < 0 || (assetCode != null && assetCode < 0)) {
            throw new OperationErrorException("Estoque mínimo e código patrimonial não podem ser negativos.");
        }

        ItemEntity item = assetCode != null ? findByCodeOrNull(assetCode) : findByNameOrNull(name);

        if (item != null) {
            if (assetCode != null && !name.equalsIgnoreCase(item.getName())) {
                throw new OperationErrorException("Encontrado outro item com nome diferente e mesmo código patrimonial.");
            }
            item.increaseQuantity(quantity);
            item.setUpdatedAt(LocalDateTime.now());
        } else {
            item = new ItemEntity(nextId++, name, assetCode, quantity, minimumStockLevel, type, createdBy);
            items.add(item);
        }

        item.setAvailable(true);
        return item;
    }

    /*@ public normal_behavior
      @   assignable item.lastRecord;
      @   ensures item.lastRecord == record;
      @*/
    public void setLastRecord(ItemEntity item, RecordEntity record) {
        item.setLastRecord(record);
    }

    /** Campos null não são alterados. */
    public ItemEntity updateItem(long id, String name, String type, Long assetCode,
                                 Integer minimumStockLevel, Integer quantity) {
        ItemEntity item = findById(id);

        if ((assetCode != null && assetCode < 0) || (minimumStockLevel != null && minimumStockLevel < 0)
                || (quantity != null && quantity < 0)) {
            throw new OperationErrorException("Valores numéricos não podem ser negativos.");
        }
        if (assetCode != null) {
            ItemEntity other = findByCodeOrNull(assetCode);
            if (other != null && other != item) {
                throw new OperationErrorException("Já existe outro item com o código patrimonial " + assetCode);
            }
        }

        if (name != null && !name.isBlank()) {
            item.setName(name);
        }
        if (type != null && !type.isBlank()) {
            item.setType(type);
        }
        if (assetCode != null) {
            item.setAssetCode(assetCode);
        }
        if (minimumStockLevel != null) {
            item.setMinimumStockLevel(minimumStockLevel);
        }
        if (quantity != null) {
            item.setQuantity(quantity);
        }

        item.setUpdatedAt(LocalDateTime.now());
        return item;
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires !target.available;
      @   assignable \nothing;
      @   signals_only ItemNotActiveException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires target.available && quantity > target.quantity;
      @   assignable \nothing;
      @   signals_only NotAvailableQuantityException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < items.size(); items.get(i).id == id);
      @   old ItemEntity target = findById(id);
      @   requires target.available && quantity <= target.quantity && quantity <= 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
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
        ItemEntity item = findById(id);

        if (!item.isAvailable()) {
            throw new ItemNotActiveException();
        }
        if (quantity > item.getQuantity()) {
            throw new NotAvailableQuantityException("Quantidade de itens disponiveis insuficientes.");
        }

        boolean wasAboveMinimum = item.getQuantity() > item.getMinimumStockLevel();

        item.decreaseQuantity(quantity);

        return wasAboveMinimum && isLowStock(item);
    }

    /** return true se, com o novo mínimo, o item já está com estoque baixo (aviso de estoque baixo). */
    /*@ public exceptional_behavior
      @   requires minimumStockLevel < 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires minimumStockLevel >= 0;
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires minimumStockLevel >= 0;
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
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
    public /*@ pure @*/ boolean isLowStock(ItemEntity item) {
        return item.getQuantity() <= item.getMinimumStockLevel();
    }

    //@ requires items != null;
    //@ ensures \result == items.size();
    public /*@ pure @*/ int count() {
        return items.size();
    }

    // Não foi utilizado o \sum porque estava estourando o tempo
    /*@ public normal_behavior
      @   requires items.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < items.size(); items.get(i) != null);
      @   ensures (long) Integer.MIN_VALUE * items.size() <= \result;
      @   ensures \result <= (long) Integer.MAX_VALUE * items.size();
      @*/
    public /*@ pure @*/ long sumAvailableItemsQuantity() {
        long total = 0;
        //@ maintaining 0 <= i && i <= items.size();
        //@ maintaining (long) Integer.MIN_VALUE * i <= total && total <= (long) Integer.MAX_VALUE * i;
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
    private /*@ pure nullable @*/ ItemEntity findByNameOrNull(String name) {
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
    private /*@ pure nullable @*/ ItemEntity findByCodeOrNull(long assetCode) {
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
    private /*@ pure nullable @*/ ItemEntity findByIdOrNull(long id) {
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

}
