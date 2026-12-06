package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.exception.UnauthorizedAccessException;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.RequestEntity;
import almoxarifado.model.RequestStatusEnum;
import almoxarifado.model.UserEntity;

import java.util.ArrayList;
import java.util.List;

public class RequestService {
    private final /*@ spec_public @*/ List<RequestEntity> requests = new ArrayList<>();
    private /*@ spec_public @*/ long nextId = 1;
    private final /*@ spec_public @*/ ItemService itemService;
    private final /*@ spec_public @*/ OperationService operationService;

    /*@ public normal_behavior
      @   ensures this.itemService == itemService && this.operationService == operationService;
      @*/
    public /*@ pure @*/ RequestService(ItemService itemService, OperationService operationService) {
        this.itemService = itemService;
        this.operationService = operationService;
    }

    /** Toda solicitação nasce PENDENTE. */
    /*@ public exceptional_behavior
      @   requires quantity <= 0 || description == null || Search.isBlank(description);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires quantity > 0 && description != null && !Search.isBlank(description);
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id != itemId);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires quantity > 0 && description != null && !Search.isBlank(description);
      @   requires (\forall int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < itemService.items.size(); itemService.items.get(i).id == itemId);
      @   requires nextId < Long.MAX_VALUE;
      @   old ItemEntity item = itemService.findById(itemId);
      @   assignable nextId, requests.values;
      @   ensures \fresh(\result) && requests.contains(\result);
      @   ensures requests.size() == \old(requests.size()) + 1;
      @   ensures \result.id == \old(nextId) && nextId == \old(nextId) + 1;
      @   ensures \result.status == RequestStatusEnum.PENDENTE;
      @   ensures \result.description == description && \result.quantity == quantity;
      @   ensures \result.user == user && \result.item == item;
      @   ensures \result.adminComment == null && \result.decidedBy == null;
      @*/
    public RequestEntity create(UserEntity user, long itemId, int quantity, /*@ nullable @*/ String description) {
        validateNewRequest(quantity, description);
        ItemEntity item = itemService.findById(itemId);

        RequestEntity request = new RequestEntity(nextId++, RequestStatusEnum.PENDENTE, description, quantity,
                user, item);
        requests.add(request);

        return request;
    }

    /**
     * Aceitar consome o item do estoque; se o consumo falhar, a solicitação continua PENDENTE.
     *
     * @return true se o consumo gerou aviso de estoque baixo.
     */
    // Caso normal sem ensures: o ESC não aplica aqui o frame de toConsume (campos do item buscado) e o caminho depois
    // da chamada fica inviável; qualquer pós-condição passaria, até 'ensures false'.
    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires !canView(admin, target);
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status != RequestStatusEnum.PENDENTE;
      @   assignable \nothing;
      @   signals_only almoxarifado.exception.ModifyStatusException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status == RequestStatusEnum.PENDENTE;
      @   requires (\forall int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i).id != target.item.id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status == RequestStatusEnum.PENDENTE;
      @   requires (\forall int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i).id == target.item.id);
      @   old ItemEntity stock = operationService.itemService.findById(target.item.id);
      @   requires !stock.available;
      @   assignable \nothing;
      @   signals_only almoxarifado.exception.ItemNotActiveException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status == RequestStatusEnum.PENDENTE;
      @   requires (\forall int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i).id == target.item.id);
      @   old ItemEntity stock = operationService.itemService.findById(target.item.id);
      @   requires stock.available && target.quantity > stock.quantity;
      @   assignable \nothing;
      @   signals_only almoxarifado.exception.NotAvailableQuantityException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status == RequestStatusEnum.PENDENTE;
      @   requires (\forall int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i).id == target.item.id);
      @   old ItemEntity stock = operationService.itemService.findById(target.item.id);
      @   requires stock.available && target.quantity <= stock.quantity && target.quantity <= 0;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status == RequestStatusEnum.PENDENTE;
      @   requires (\forall int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < operationService.itemService.items.size();
      @                operationService.itemService.items.get(i).id == target.item.id);
      @   old ItemEntity stock = operationService.itemService.findById(target.item.id);
      @   requires stock.available && 0 < target.quantity && target.quantity <= stock.quantity;
      @   requires operationService.recordService.nextId < Long.MAX_VALUE;
      @   assignable stock.quantity, stock.available, stock.lastRecord,
      @              operationService.recordService.nextId, operationService.recordService.records.values,
      @              target.status, target.adminComment, target.updatedAt, target.decidedBy;
      @*/
    public boolean accept(long id, /*@ nullable @*/ String adminComment, UserEntity admin) {
        RequestEntity request = findById(id, admin);

        request.validateStatus(RequestStatusEnum.ACEITO);

        boolean lowStockAlert = operationService.toConsume(request.getUser(), request.getItem().getId(),
                request.getQuantity());

        request.update(RequestStatusEnum.ACEITO, adminComment, admin);

        return lowStockAlert;
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires !canView(admin, target);
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status != RequestStatusEnum.PENDENTE;
      @   assignable \nothing;
      @   signals_only almoxarifado.exception.ModifyStatusException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(admin, target) && target.status == RequestStatusEnum.PENDENTE;
      @   assignable target.status, target.adminComment, target.updatedAt, target.decidedBy;
      @   ensures target.status == RequestStatusEnum.RECUSADO && target.adminComment == adminComment
      @           && target.decidedBy == admin;
      @*/
    public void decline(long id, /*@ nullable @*/ String adminComment, UserEntity admin) {
        RequestEntity request = findById(id, admin);

        request.update(RequestStatusEnum.RECUSADO, adminComment, admin);
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires !canView(user, target);
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(user, target) && target.status != RequestStatusEnum.PENDENTE;
      @   assignable \nothing;
      @   signals_only almoxarifado.exception.ModifyStatusException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(user, target) && target.status == RequestStatusEnum.PENDENTE;
      @   assignable target.status, target.adminComment, target.updatedAt, target.decidedBy;
      @   ensures target.status == RequestStatusEnum.CANCELADO && target.adminComment == null
      @           && target.decidedBy == null;
      @*/
    public void cancel(long id, UserEntity user) {
        RequestEntity request = findById(id, user);

        request.update(RequestStatusEnum.CANCELADO, null, null);
    }

    /** Administrador vê todas; usuário comum vê apenas as suas. */
    /*@ public normal_behavior
      @   requires requests.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= requests.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size(); canView(viewer, \result.get(k)));
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < requests.size(); \result.values[k] == requests.values[j]));
      @   ensures (\forall int j; 0 <= j && j < requests.size();
      @               canView(viewer, requests.get(j)) ==> \result.values.contains(requests.values[j]));
      @*/
    public List<RequestEntity> findAll(UserEntity viewer) {
        List<RequestEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= requests.size();
        //@ maintaining result.size() <= i;
        //@ maintaining (\forall int k; 0 <= k && k < result.size(); canView(viewer, result.values[k]));
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == requests.values[j]));
        //@ maintaining (\forall int j; 0 <= j && j < i;
        //@                 canView(viewer, requests.values[j]) ==> result.values.contains(requests.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing requests.size() - i;
        for (int i = 0; i < requests.size(); i++) {
            RequestEntity request = requests.get(i);
            if (canView(viewer, request)) {
                result.add(request);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires requests.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= requests.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               \result.get(k).status == status && canView(viewer, \result.get(k)));
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < requests.size(); \result.values[k] == requests.values[j]));
      @   ensures (\forall int j; 0 <= j && j < requests.size();
      @               requests.get(j).status == status && canView(viewer, requests.get(j))
      @               ==> \result.values.contains(requests.values[j]));
      @*/
    public List<RequestEntity> findByStatus(UserEntity viewer, RequestStatusEnum status) {
        List<RequestEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= requests.size();
        //@ maintaining result.size() <= i;
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 result.values[k].status == status && canView(viewer, result.values[k]));
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == requests.values[j]));
        //@ maintaining (\forall int j; 0 <= j && j < i;
        //@                 requests.values[j].status == status && canView(viewer, requests.values[j])
        //@                 ==> result.values.contains(requests.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing requests.size() - i;
        for (int i = 0; i < requests.size(); i++) {
            RequestEntity request = requests.get(i);
            if (request.getStatus() == status && canView(viewer, request)) {
                result.add(request);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires requests.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= requests.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               \result.get(k).item.id == itemId && canView(viewer, \result.get(k)));
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < requests.size(); \result.values[k] == requests.values[j]));
      @   ensures (\forall int j; 0 <= j && j < requests.size();
      @               requests.get(j).item.id == itemId && canView(viewer, requests.get(j))
      @               ==> \result.values.contains(requests.values[j]));
      @*/
    public List<RequestEntity> findByItem(UserEntity viewer, long itemId) {
        List<RequestEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= requests.size();
        //@ maintaining result.size() <= i;
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 result.values[k].item.id == itemId && canView(viewer, result.values[k]));
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == requests.values[j]));
        //@ maintaining (\forall int j; 0 <= j && j < i;
        //@                 requests.values[j].item.id == itemId && canView(viewer, requests.values[j])
        //@                 ==> result.values.contains(requests.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing requests.size() - i;
        for (int i = 0; i < requests.size(); i++) {
            RequestEntity request = requests.get(i);
            if (request.getItem().getId() == itemId && canView(viewer, request)) {
                result.add(request);
            }
        }
        return result;
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i).id != id);
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires !canView(viewer, target);
      @   signals_only UnauthorizedAccessException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < requests.size(); requests.get(i).id == id);
      @   old RequestEntity target = findByIdOrNull(id);
      @   requires canView(viewer, target);
      @   ensures \result == target && \result.id == id;
      @*/
    public /*@ spec_pure @*/ RequestEntity findById(long id, UserEntity viewer) {
        /*@ nullable @*/ RequestEntity request = findByIdOrNull(id);
        requireVisible(request, id, viewer);
        return request;
    }

    // Sem \num_of: o OpenJML não o implementa nas provas ("num_of not implemented for proofs, and causes
    // inconsistencies"), então o contrato fica nos limites e nos casos extremos.
    /*@ public normal_behavior
      @   requires requests.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   ensures 0 <= \result && \result <= requests.size();
      @   ensures (\forall int i; 0 <= i && i < requests.size(); requests.get(i).status != status) ==> \result == 0;
      @   ensures (\forall int i; 0 <= i && i < requests.size(); requests.get(i).status == status)
      @           ==> \result == requests.size();
      @*/
    public /*@ pure @*/ int countByStatus(RequestStatusEnum status) {
        int total = 0;
        //@ maintaining 0 <= i && i <= requests.size();
        //@ maintaining 0 <= total && total <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; requests.get(k).status != status) ==> total == 0;
        //@ maintaining (\forall int k; 0 <= k && k < i; requests.get(k).status == status) ==> total == i;
        //@ decreasing requests.size() - i;
        for (int i = 0; i < requests.size(); i++) {
            RequestEntity request = requests.get(i);
            if (request.getStatus() == status) {
                total++;
            }
        }
        return total;
    }

    /*@ private normal_behavior
      @   ensures \result <==> (viewer.isAdmin() || request.user.id == viewer.id);
      @*/
    private /*@ spec_public pure @*/ boolean canView(UserEntity viewer, RequestEntity request) {
        return viewer.isAdmin() || request.getUser().getId() == viewer.getId();
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < requests.size(); requests.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < requests.size(); requests.get(i).id != id);
      @   ensures \result != null ==> requests.contains(\result) && \result.id == id;
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < requests.size(); requests.get(i) == \result
      @                                 && (\forall int k; 0 <= k && k < i; requests.get(k).id != id));
      @*/
    private /*@ spec_public spec_pure nullable @*/ RequestEntity findByIdOrNull(long id) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; requests.get(k).id != id);
        //@ decreasing requests.size() - i;
        for (int i = 0; i < requests.size(); i++) {
            RequestEntity request = requests.get(i);
            if (request.getId() == id) {
                return request;
            }
        }
        return null;
    }

    // Os throws de findById ficam num método separado: lançados direto, o ESC esquece o conteúdo de requests no
    // caminho que continua.
    // Long.toString explícito: a conversão implícita de long na concatenação não tem especificação no OpenJML.
    /*@ private exceptional_behavior
      @   requires request == null;
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also private exceptional_behavior
      @   requires request != null && !canView(viewer, request);
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also private normal_behavior
      @   requires request != null && canView(viewer, request);
      @   assignable \nothing;
      @*/
    private void requireVisible(/*@ nullable @*/ RequestEntity request, long id, UserEntity viewer) {
        if (request == null) {
            throw new EntityNotFoundException("Solicitação não encontrado com id='" + Long.toString(id) + "'");
        }
        if (!canView(viewer, request)) {
            throw new UnauthorizedAccessException("O usuário='" + viewer.getEmail()
                    + "' está tentando obter a solicitação de outro usuário");
        }
    }

    // Os throws de create ficam num método separado: lançados direto, o ESC esquece o conteúdo de requests.
    // Search.isBlank no lugar de String.isBlank (mesmo resultado): String.isBlank não tem especificação no OpenJML.
    /*@ private exceptional_behavior
      @   requires quantity <= 0 || description == null || Search.isBlank(description);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also private normal_behavior
      @   requires quantity > 0 && description != null && !Search.isBlank(description);
      @   assignable \nothing;
      @*/
    private static void validateNewRequest(int quantity, /*@ nullable @*/ String description) {
        if (quantity <= 0) {
            throw new OperationErrorException("Quantidade deve ser positiva.");
        }
        if (description == null || Search.isBlank(description)) {
            throw new OperationErrorException("Descrição não pode ser vazia.");
        }
    }
}
