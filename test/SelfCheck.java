import almoxarifado.exception.ItemNotActiveException;
import almoxarifado.exception.ModifyStatusException;
import almoxarifado.exception.NotAvailableQuantityException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.exception.UnauthorizedAccessException;
import almoxarifado.model.AssetEntity;
import almoxarifado.model.AssetStatusEnum;
import almoxarifado.model.InventoryCountEntity;
import almoxarifado.model.InventoryStatusEnum;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.KitEntity;
import almoxarifado.model.LoanEntity;
import almoxarifado.model.LotEntity;
import almoxarifado.model.RecordEntity;
import almoxarifado.model.RecordOperationEnum;
import almoxarifado.model.RequestEntity;
import almoxarifado.model.RequestStatusEnum;
import almoxarifado.model.Role;
import almoxarifado.model.UserEntity;
import almoxarifado.service.AbcCurve;
import almoxarifado.service.InventoryService;
import almoxarifado.service.ItemService;
import almoxarifado.service.KitService;
import almoxarifado.service.LoanService;
import almoxarifado.service.OperationService;
import almoxarifado.service.RecordService;
import almoxarifado.service.RequestService;
import almoxarifado.service.UserService;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Verifica as regras de negócio centrais. Rodar com: java -ea -cp out SelfCheck */
public class SelfCheck {
    static final LocalDate TODAY = LocalDate.now();

    public static void main(String[] args) {
        UserService users = new UserService();
        ItemService items = new ItemService();
        RecordService records = new RecordService();
        OperationService ops = new OperationService(items, records);
        LoanService loans = new LoanService();
        RequestService requests = new RequestService(items, ops, loans);
        KitService kits = new KitService(items, ops);
        InventoryService inventory = new InventoryService(items, ops);

        UserEntity admin = users.save("Admin", "admin@gmail.com", "admin");
        users.updateRole("admin@gmail.com", Role.ADMIN);
        assert users.authenticate("admin@gmail.com", "admin") == admin;
        UserEntity ana = users.save("Ana", "ana@gmail.com", "12345");
        users.updateRole("ana@gmail.com", Role.ADMIN);
        UserEntity joao = users.save("João", "joao@gmail.com", "12345");

        // Cadastro: mesmo código patrimonial soma; mesmo código patrimonial com outro nome é rejeitado.
        ops.toRegister("Lápis", 10, 3, "unidade", 100L, 150, null, admin);
        ItemEntity lapis = items.findByCode(100);
        ops.toRegister("lápis", 5, 3, "unidade", 100L, 150, null, admin);
        assert lapis.getQuantity() == 15 && items.count() == 1 && lapis.getLots().size() == 2;
        assertThrows(OperationErrorException.class,
                () -> ops.toRegister("Caneta", 1, 0, "unidade", 100L, 0, null, admin));
        assert lapis.getLastRecord().getOperation() == RecordOperationEnum.CADASTRO;

        // Estoque mínimo: aviso só quando o consumo faz cruzar o mínimo, uma única vez.
        assert !ops.toConsume(admin, lapis.getId(), 11);   // 15 -> 4 (ainda acima de 3)
        assert ops.toConsume(admin, lapis.getId(), 1);     // 4 -> 3 (chegou ao mínimo: avisa)
        assert !ops.toConsume(admin, lapis.getId(), 1);    // 3 -> 2 (já estava no mínimo: não repete)
        assert lapis.getLastRecord().getOperation() == RecordOperationEnum.CONSUMO;
        assert items.updateMinimumStockLevel(lapis.getId(), 2);   // novo mínimo já atingido: avisa
        assert !items.updateMinimumStockLevel(lapis.getId(), 1);

        // Consumo: só com quantidade suficiente; ao zerar, o item fica indisponível.
        assertThrows(NotAvailableQuantityException.class, () -> ops.toConsume(admin, lapis.getId(), 3));
        ops.toConsume(admin, lapis.getId(), 2);            // 2 -> 0
        assert lapis.getQuantity() == 0 && !lapis.isAvailable() && lapis.getLots().isEmpty();
        assertThrows(ItemNotActiveException.class, () -> ops.toConsume(admin, lapis.getId(), 1));

        // Lotes FEFO: sai primeiro o que vence antes; mesma validade respeita a ordem de entrada; sem validade por último.
        LocalDate soon = TODAY.plusDays(5);
        LocalDate later = TODAY.plusDays(30);
        ops.toRegister("Leite", 10, 2, "caixa", null, 500, later, admin);
        ItemEntity leite = items.findByName("Leite");
        ops.toRegister("Leite", 3, 2, "caixa", null, 500, null, admin);
        ops.toRegister("Leite", 5, 2, "caixa", null, 500, soon, admin);
        ops.toRegister("Leite", 4, 2, "caixa", null, 500, soon, admin);
        assert lotQuantities(leite).equals(List.of(5, 4, 10, 3)) : lotQuantities(leite);
        ops.toConsume(admin, leite.getId(), 7);            // leva o lote de 5 e 2 do lote de 4
        assert lotQuantities(leite).equals(List.of(2, 10, 3)) && leite.getLots().get(0).getExpiresAt().equals(soon);
        assert items.findWithLotsExpiringUntil(TODAY.plusDays(5)).contains(leite);
        assert !items.findWithLotsExpiringUntil(TODAY.plusDays(4)).contains(leite);

        // Reserva: solicitação pendente segura as unidades; consumo direto só usa as livres.
        RequestEntity big = requests.create(joao, leite.getId(), 10, "festa");   // 15 no total, 10 reservados
        assert leite.getReserved() == 10 && leite.getFreeQuantity() == 5;
        assertThrows(NotAvailableQuantityException.class, () -> ops.toConsume(admin, leite.getId(), 6));
        assertThrows(NotAvailableQuantityException.class, () -> requests.create(joao, leite.getId(), 6, "mais"));
        assertThrows(OperationErrorException.class, () -> ops.toDelete(leite.getId(), admin)); // há reserva
        requests.cancel(big.getId(), joao);
        assert leite.getReserved() == 0 && leite.getQuantity() == 15;

        // Solicitações: nascem PENDENTE, só saem de PENDENTE; aceitar consome a reserva.
        ops.toRegister("Papel A4", 20, 0, "resma", null, 2500, null, admin);
        ItemEntity papel = items.findByName("Papel A4");
        RequestEntity r1 = requests.create(joao, papel.getId(), 4, "aula");
        assert r1.getStatus() == RequestStatusEnum.PENDENTE && papel.getReserved() == 4;
        assert !requests.accept(r1.getId(), "ok", admin);   // 20 -> 16, mínimo 0
        assert r1.getStatus() == RequestStatusEnum.ACEITO && papel.getQuantity() == 16 && r1.getDecidedBy() == admin;
        assert papel.getReserved() == 0;
        assertThrows(ModifyStatusException.class, () -> requests.cancel(r1.getId(), joao));

        assertThrows(NotAvailableQuantityException.class, () -> requests.create(joao, papel.getId(), 100, "muito"));
        RequestEntity r2 = requests.create(joao, papel.getId(), 6, "prova");
        requests.decline(r2.getId(), "sem verba", admin);
        assert r2.getStatus() == RequestStatusEnum.RECUSADO && papel.getReserved() == 0;
        RequestEntity pending = requests.create(joao, papel.getId(), 2, "fica pendente");

        UserEntity maria = users.save("Maria", "maria@gmail.com", "12345");
        assertThrows(UnauthorizedAccessException.class, () -> requests.findById(r1.getId(), maria));
        assert requests.findAll(maria).isEmpty() && requests.findAll(admin).size() == 4;

        // Kit atômico: se faltar um componente, nada muda.
        ops.toRegister("Caneta", 3, 1, "unidade", null, 200, null, admin);
        ItemEntity caneta = items.findByName("Caneta");
        KitEntity kit = kits.create("Kit prova", new long[]{papel.getId(), caneta.getId()}, new int[]{1, 5});
        int recordsBefore = records.findAll(null).size();
        assertThrows(NotAvailableQuantityException.class, () -> kits.deliver(kit.getId(), 1, admin));
        assert papel.getQuantity() == 16 && caneta.getQuantity() == 3 && records.findAll(null).size() == recordsBefore;
        ops.toRegister("Caneta", 7, 1, "unidade", null, 200, null, admin);
        List<ItemEntity> lowStock = kits.deliver(kit.getId(), 2, admin);   // 2 papéis, 10 canetas
        assert papel.getQuantity() == 14 && caneta.getQuantity() == 0 && lowStock.equals(List.of(caneta));
        assertThrows(OperationErrorException.class,
                () -> kits.create("Repetido", new long[]{papel.getId(), papel.getId()}, new int[]{1, 1}));

        // Inventário: congela o item; divergência pequena ajusta direto, grande precisa de outro admin.
        assert !inventoryNeedsApproval(100, 110) && inventoryNeedsApproval(100, 111);
        assert !inventoryNeedsApproval(0, 0) && inventoryNeedsApproval(0, 1);

        InventoryCountEntity c1 = inventory.open(leite.getId(), admin);
        assertThrows(OperationErrorException.class, () -> ops.toConsume(admin, leite.getId(), 1));
        assertThrows(OperationErrorException.class, () -> requests.create(joao, leite.getId(), 1, "durante"));
        assertThrows(OperationErrorException.class, () -> inventory.open(leite.getId(), admin));
        assert inventory.close(c1.getId(), 14, null, admin);          // 15 -> 14, dentro dos 10%
        assert c1.getStatus() == InventoryStatusEnum.CONCLUIDA && leite.getQuantity() == 14 && !leite.isFrozen();
        assert leite.getLastRecord().getOperation() == RecordOperationEnum.AJUSTE_SAIDA;

        InventoryCountEntity c2 = inventory.open(papel.getId(), admin);   // 14 no sistema, 2 reservados
        assertThrows(OperationErrorException.class, () -> inventory.close(c2.getId(), 1, "sumiu", admin)); // < reservado
        assertThrows(OperationErrorException.class, () -> inventory.close(c2.getId(), 30, null, admin));   // sem justificativa
        assert !inventory.close(c2.getId(), 30, "caixa achada no depósito", admin);
        assert c2.getStatus() == InventoryStatusEnum.AGUARDANDO_APROVACAO && papel.getQuantity() == 14;
        assertThrows(UnauthorizedAccessException.class, () -> inventory.approve(c2.getId(), admin)); // quem contou
        inventory.approve(c2.getId(), ana);
        assert papel.getQuantity() == 30 && !papel.isFrozen() && c2.getDecidedBy() == ana;
        assert papel.getLastRecord().getOperation() == RecordOperationEnum.AJUSTE_ENTRADA;

        InventoryCountEntity c3 = inventory.open(papel.getId(), admin);
        inventory.close(c3.getId(), 2, "contagem errada", admin);
        inventory.reject(c3.getId(), ana);
        assert c3.getStatus() == InventoryStatusEnum.REJEITADA && papel.getQuantity() == 30 && !papel.isFrozen();

        // Empréstimo patrimonial: atraso bloqueia novos empréstimos e solicitações.
        AssetEntity notebook = loans.registerAsset("Notebook Dell", 500);
        AssetEntity projetor = loans.registerAsset("Projetor", 501);
        assertThrows(OperationErrorException.class, () -> loans.registerAsset("Outro", 500));
        LoanEntity loan = loans.lend(notebook.getId(), joao, 5, TODAY.minusDays(20), admin);  // venceu há 15 dias
        assert notebook.getStatus() == AssetStatusEnum.EMPRESTADO && notebook.getCurrentLoan() == loan;
        assertThrows(ModifyStatusException.class, () -> loans.lend(notebook.getId(), maria, 5, TODAY, admin));
        assertThrows(ModifyStatusException.class,
                () -> loans.changeAssetStatus(notebook.getId(), AssetStatusEnum.EM_MANUTENCAO));
        assert loans.hasOverdueLoan(joao, TODAY) && loans.findOverdue(TODAY).equals(List.of(loan));
        assertThrows(UnauthorizedAccessException.class, () -> loans.lend(projetor.getId(), joao, 5, TODAY, admin));
        assertThrows(UnauthorizedAccessException.class, () -> requests.create(joao, papel.getId(), 1, "bloqueado"));
        assertThrows(OperationErrorException.class, () -> loans.giveBack(notebook.getId(), TODAY.minusDays(30)));
        loans.giveBack(notebook.getId(), TODAY);
        assert loan.wasReturnedLate() && notebook.getStatus() == AssetStatusEnum.DISPONIVEL
                && notebook.getCurrentLoan() == null && !loans.hasOverdueLoan(joao, TODAY);
        requests.decline(requests.create(joao, papel.getId(), 1, "liberado").getId(), null, admin);
        loans.changeAssetStatus(projetor.getId(), AssetStatusEnum.BAIXADO);
        assert !AssetEntity.canChange(AssetStatusEnum.BAIXADO, AssetStatusEnum.DISPONIVEL);
        assertThrows(ModifyStatusException.class, () -> loans.lend(projetor.getId(), maria, 5, TODAY, admin));

        // Curva ABC: A enquanto o acumulado antes do item < 80%, B < 95%, senão C.
        assert Arrays.equals(AbcCurve.classify(new long[]{50, 30, 15, 5}), new char[]{'A', 'A', 'B', 'C'});
        assert Arrays.equals(AbcCurve.classify(new long[]{100}), new char[]{'A'});
        assert Arrays.equals(AbcCurve.classify(new long[]{0, 0}), new char[]{'C', 'C'});
        assert AbcCurve.classify(new long[0]).length == 0;
        List<AbcCurve.Row> abc = AbcCurve.report(items.findAllItems(null), records.findAll(null));
        assert abc.size() == items.count() && abc.get(0).curveClass() == 'A';
        for (int i = 0; i + 1 < abc.size(); i++) {
            assert abc.get(i).consumedValueCents() >= abc.get(i + 1).consumedValueCents();
            assert abc.get(i).curveClass() <= abc.get(i + 1).curveClass();
        }

        // Exclusão: zera e torna indisponível, mantendo o histórico (depois de resolver a reserva pendente).
        requests.decline(pending.getId(), null, admin);
        ops.toDelete(papel.getId(), admin);
        assert papel.getQuantity() == 0 && !papel.isAvailable();
        assert papel.getLastRecord().getOperation() == RecordOperationEnum.EXCLUSAO;

        // Invariantes de todos os itens ao final.
        for (ItemEntity item : items.findAllItems(null)) {
            checkInvariants(item, requests.findByItem(admin, item.getId()), records.findByItem(item.getId()));
        }

        System.out.println("SelfCheck OK");
    }

    /** Lotes positivos, em ordem FEFO e somando a quantidade; reserva = pendentes; quantidade = saldo do histórico. */
    private static void checkInvariants(ItemEntity item, List<RequestEntity> itemRequests, List<RecordEntity> itemRecords) {
        int lotsSum = 0;
        for (int i = 0; i < item.getLots().size(); i++) {
            LotEntity lot = item.getLots().get(i);
            assert lot.getQuantity() > 0;
            if (i > 0) {
                LocalDate previous = item.getLots().get(i - 1).getExpiresAt();
                assert lot.getExpiresAt() == null || (previous != null && !previous.isAfter(lot.getExpiresAt()))
                        : item + " fora de ordem FEFO";
            }
            lotsSum += lot.getQuantity();
        }
        assert lotsSum == item.getQuantity() : item + " soma dos lotes";
        assert 0 <= item.getReserved() && item.getReserved() <= item.getQuantity() : item + " reserva";
        assert item.isAvailable() == (item.getQuantity() > 0);

        int pendingSum = 0;
        for (RequestEntity request : itemRequests) {
            if (request.getStatus() == RequestStatusEnum.PENDENTE) {
                pendingSum += request.getQuantity();
            }
        }
        assert pendingSum == item.getReserved() : item + " reserva != pendentes";

        int balance = 0;
        for (RecordEntity record : itemRecords) {
            switch (record.getOperation()) {
                case CADASTRO, AJUSTE_ENTRADA -> balance += record.getQuantity();
                case CONSUMO, EXCLUSAO, AJUSTE_SAIDA -> balance -= record.getQuantity();
            }
        }
        assert balance == item.getQuantity() : item + " saldo do histórico " + balance;
    }

    private static List<Integer> lotQuantities(ItemEntity item) {
        return item.getLots().stream().map(LotEntity::getQuantity).toList();
    }

    // needsApproval é package-private no service; testamos pelo efeito em uma instância descartável.
    private static boolean inventoryNeedsApproval(int system, int counted) {
        ItemService items = new ItemService();
        InventoryService inventory = new InventoryService(items, new OperationService(items, new RecordService()));
        UserEntity user = new UserEntity(1, "x", "x@gmail.com", "", Role.ADMIN);
        ItemEntity item = items.createItem("x", Math.max(system, 1), 0, "un", null, 0, null, user);
        if (system == 0) {
            item.consume(1);
        }
        InventoryCountEntity count = inventory.open(item.getId(), user);
        return !inventory.close(count.getId(), counted, "j", user);
    }

    private static void assertThrows(Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            assert type.isInstance(e) : "esperava " + type.getSimpleName() + ", veio " + e;
            return;
        }
        throw new AssertionError("esperava " + type.getSimpleName());
    }
}
