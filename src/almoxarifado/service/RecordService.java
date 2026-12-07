package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.RecordEntity;
import almoxarifado.model.RecordOperationEnum;
import almoxarifado.model.UserEntity;

import java.util.ArrayList;
import java.util.List;

public class RecordService {
    private final /*@ spec_public @*/ List<RecordEntity> records = new ArrayList<>();
    private /*@ spec_public @*/ long nextId = 1;

    // A lista só cresce (não há remoção), então os ids são sequenciais: o i-ésimo registro tem id i + 1.
    //@ public invariant nextId == records.size() + 1;
    //@ public invariant (\forall int i; 0 <= i && i < records.size(); records.values[i] != null && records.values[i].id == i + 1);
    //@ public initially nextId == 1 && records.size() == 0;
    //@ public constraint nextId >= \old(nextId) && records.size() >= \old(records.size());

    /*@ public normal_behavior
      @   requires nextId < Long.MAX_VALUE;
      @   requires quantity >= 0;
      @   assignable nextId, records.values;
      @   ensures \fresh(\result) && records.contains(\result);
      @   ensures records.size() == \old(records.size()) + 1;
      @   ensures \result.id == \old(nextId) && nextId == \old(nextId) + 1;
      @   ensures \result.user == user && \result.item == item;
      @   ensures \result.quantity == quantity && \result.operation == operation;
      @*/
    public RecordEntity save(UserEntity user, ItemEntity item, int quantity, RecordOperationEnum operation) {
        RecordEntity record = new RecordEntity(nextId++, user, item, quantity, operation);
        records.add(record);
        return record;
    }

    /** Filtra pelo nome do item (todas as palavras da busca precisam aparecer). */
    /*@ public normal_behavior
      @   requires records.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   requires searchQuery == null || Search.isBlank(searchQuery);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() == records.size();
      @   ensures (\forall int i; 0 <= i && i < records.size(); \result.get(i) == records.get(i));
      @ also public behavior
      @   requires records.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   requires searchQuery != null && !Search.isBlank(searchQuery);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= records.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < records.size(); \result.values[k] == records.values[j]));
      @*/
    public List<RecordEntity> findAll(/*@ nullable @*/ String searchQuery) {
        // Calculado antes do laço: depois do primeiro result.add o ESC não liga o isBlank da chamada ao requires.
        boolean matchAll = searchQuery == null || Search.isBlank(searchQuery);
        List<RecordEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= records.size();
        //@ maintaining result.size() <= i;
        //@ maintaining matchAll ==> result.size() == i;
        //@ maintaining matchAll ==> (\forall int k; 0 <= k && k < i; result.values[k] == records.values[k]);
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == records.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing records.size() - i;
        for (int i = 0; i < records.size(); i++) {
            RecordEntity record = records.get(i);
            if (matchAll || Search.matchesAllTokens(record.getItem().getName(), searchQuery)) {
                result.add(record);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < records.size(); records.get(i).id == id);
      @   ensures records.contains(\result) && \result.id == id;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i).id != id);
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ pure @*/ RecordEntity findById(long id) {
        /*@ nullable @*/ RecordEntity record = findByIdOrNull(id);
        if (record == null) {
            throw new EntityNotFoundException("Registro não encontrado com o id informado.");
        }
        return record;
    }

    /*@ public normal_behavior
      @   requires records.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= records.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size(); \result.get(k).item.id == itemId);
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < records.size(); \result.values[k] == records.values[j]));
      @   ensures (\forall int j; 0 <= j && j < records.size();
      @               records.get(j).item.id == itemId ==> \result.values.contains(records.values[j]));
      @*/
    public List<RecordEntity> findByItem(long itemId) {
        List<RecordEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= records.size();
        //@ maintaining result.size() <= i;
        //@ maintaining (\forall int k; 0 <= k && k < result.size(); result.values[k].item.id == itemId);
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == records.values[j]));
        //@ maintaining (\forall int j; 0 <= j && j < i;
        //@                 records.values[j].item.id == itemId ==> result.values.contains(records.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing records.size() - i;
        for (int i = 0; i < records.size(); i++) {
            RecordEntity record = records.get(i);
            if (record.getItem().getId() == itemId) {
                result.add(record);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires records.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= records.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size(); \result.get(k).user.id == userId);
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < records.size(); \result.values[k] == records.values[j]));
      @   ensures (\forall int j; 0 <= j && j < records.size();
      @               records.get(j).user.id == userId ==> \result.values.contains(records.values[j]));
      @*/
    public List<RecordEntity> findByUser(long userId) {
        List<RecordEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= records.size();
        //@ maintaining result.size() <= i;
        //@ maintaining (\forall int k; 0 <= k && k < result.size(); result.values[k].user.id == userId);
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == records.values[j]));
        //@ maintaining (\forall int j; 0 <= j && j < i;
        //@                 records.values[j].user.id == userId ==> result.values.contains(records.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing records.size() - i;
        for (int i = 0; i < records.size(); i++) {
            RecordEntity record = records.get(i);
            if (record.getUser().getId() == userId) {
                result.add(record);
            }
        }
        return result;
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < records.size(); records.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < records.size(); records.get(i).id != id);
      @   ensures \result != null ==> records.contains(\result) && \result.id == id;
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < records.size(); records.get(i) == \result);
      @*/
    private /*@ pure nullable @*/ RecordEntity findByIdOrNull(long id) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; records.get(k).id != id);
        //@ decreasing records.size() - i;
        for (int i = 0; i < records.size(); i++) {
            RecordEntity record = records.get(i);
            if (record.getId() == id) {
                return record;
            }
        }
        return null;
    }
}
