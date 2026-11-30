package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.NotAvailableQuantityException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.KitEntity;
import almoxarifado.model.UserEntity;

import java.util.ArrayList;
import java.util.List;

public class KitService {
    private final List<KitEntity> kits = new ArrayList<>();
    private long nextId = 1;
    private final ItemService itemService;
    private final OperationService operationService;

    public KitService(ItemService itemService, OperationService operationService) {
        this.itemService = itemService;
        this.operationService = operationService;
    }

    /** itemIds[i] entra com quantities[i] unidades. Sem itens repetidos, quantidades positivas. */
    public KitEntity create(String name, long[] itemIds, int[] quantities) {
        if (name == null || name.isBlank()) {
            throw new OperationErrorException("Nome do kit não pode ser vazio.");
        }
        if (itemIds.length == 0 || itemIds.length != quantities.length) {
            throw new OperationErrorException("Kit precisa de ao menos um item, cada um com sua quantidade.");
        }
        List<KitEntity.Component> components = new ArrayList<>();
        for (int i = 0; i < itemIds.length; i++) {
            if (quantities[i] <= 0) {
                throw new OperationErrorException("Quantidade deve ser positiva.");
            }
            for (int j = 0; j < i; j++) {
                if (itemIds[j] == itemIds[i]) {
                    throw new OperationErrorException("Item #" + itemIds[i] + " repetido no kit.");
                }
            }
            components.add(new KitEntity.Component(itemService.findById(itemIds[i]), quantities[i]));
        }
        KitEntity kit = new KitEntity(nextId++, name, components);
        kits.add(kit);
        return kit;
    }

    public List<KitEntity> findAll() {
        return new ArrayList<>(kits);
    }

    public KitEntity findById(long id) {
        for (KitEntity kit : kits) {
            if (kit.getId() == id) {
                return kit;
            }
        }
        throw new EntityNotFoundException("Kit não encontrado com id=" + id);
    }

    /**
     * Entrega times unidades do kit de forma atômica: confere todos os componentes e só então consome.
     * Se faltar qualquer componente, nada é alterado (nem estoque, nem registros).
     *
     * @return itens que dispararam aviso de estoque baixo.
     */
    public List<ItemEntity> deliver(long kitId, int times, UserEntity user) {
        if (times <= 0) {
            throw new OperationErrorException("Quantidade de kits deve ser positiva.");
        }
        KitEntity kit = findById(kitId);

        for (KitEntity.Component component : kit.getComponents()) {
            int needed = Math.multiplyExact(component.quantity(), times);
            if (!component.item().canConsume(needed)) {
                throw new NotAvailableQuantityException("Kit não entregue: " + component.item().getName()
                        + " precisa de " + needed + " e tem " + component.item().getFreeQuantity()
                        + " livre(s)" + (component.item().isFrozen() ? " (em inventário)" : "") + ".");
            }
        }

        // Sem repetição de itens, cada consumo abaixo é exatamente o que foi conferido acima: nenhum falha.
        List<ItemEntity> lowStock = new ArrayList<>();
        for (KitEntity.Component component : kit.getComponents()) {
            if (operationService.toConsume(user, component.item().getId(), component.quantity() * times)) {
                lowStock.add(component.item());
            }
        }
        return lowStock;
    }
}
