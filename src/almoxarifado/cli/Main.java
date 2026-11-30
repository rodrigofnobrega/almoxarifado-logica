package almoxarifado.cli;

import almoxarifado.model.AssetStatusEnum;
import almoxarifado.model.ItemEntity;
import almoxarifado.model.RecordEntity;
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

import java.io.FileOutputStream;
import java.io.FileDescriptor;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Scanner;

/** Interface de linha de comando. Faz o papel dos controllers + Spring Security da API. */
public class Main {
    static final String ADMIN_EMAIL = "admin@gmail.com";
    static final String ADMIN_PASSWORD = "admin";

    private final Scanner in = new Scanner(System.in, StandardCharsets.UTF_8);
    private final UserService userService = new UserService();
    private final ItemService itemService = new ItemService();
    private final RecordService recordService = new RecordService();
    private final OperationService operationService = new OperationService(itemService, recordService);
    private final LoanService loanService = new LoanService();
    private final RequestService requestService = new RequestService(itemService, operationService, loanService);
    private final KitService kitService = new KitService(itemService, operationService);
    private final InventoryService inventoryService = new InventoryService(itemService, operationService);

    private UserEntity currentUser;

    public static void main(String[] args) {
        // Fixa UTF-8 independente do locale do sistema (senão acentos viram '?').
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        new Main().run();
    }

    private void run() {
        seedAdmin();
        System.out.println("=== Controle de Almoxarifado ===");
        System.out.println("Administrador padrão: " + ADMIN_EMAIL + " / " + ADMIN_PASSWORD);

        while (true) {
            String option = currentUser == null ? guestMenu() : userMenu();
            if (option == null) {
                return; // fim da entrada
            }
            try {
                if (currentUser == null) {
                    if (!handleGuest(option)) {
                        return;
                    }
                } else {
                    handleUser(option);
                }
            } catch (NumberFormatException e) {
                System.out.println("Erro: valor numérico inválido.");
            } catch (IllegalArgumentException e) {
                System.out.println("Erro: opção inválida.");
            } catch (RuntimeException e) {
                System.out.println("Erro: " + e.getMessage());
            }
        }
    }

    // Cria o administrador inicial pelas mesmas operações públicas usadas por qualquer usuário.
    private void seedAdmin() {
        userService.save("Administrador", ADMIN_EMAIL, ADMIN_PASSWORD);
        userService.updateRole(ADMIN_EMAIL, Role.ADMIN);
    }

    private String guestMenu() {
        System.out.println();
        System.out.println("1) Entrar  2) Cadastrar usuário  0) Sair");
        return prompt("> ");
    }

    private boolean handleGuest(String option) {
        switch (option) {
            case "1" -> {
                currentUser = userService.authenticate(prompt("E-mail: "), prompt("Senha: "));
                System.out.println("Bem-vindo(a), " + currentUser.getName() + "!");
            }
            case "2" -> {
                UserEntity user = userService.save(prompt("Nome: "), prompt("E-mail: "), prompt("Senha: "));
                System.out.println("Usuário #" + user.getId() + " criado.");
            }
            case "0" -> {
                return false;
            }
            default -> System.out.println("Opção inválida.");
        }
        return true;
    }

    private String userMenu() {
        System.out.println();
        System.out.println("[" + currentUser.getEmail() + "]");
        System.out.println(" 1) Listar itens          2) Ver item             3) Nova solicitação");
        System.out.println(" 4) Listar solicitações   5) Solicitações por status");
        System.out.println(" 6) Cancelar solicitação  7) Alterar nome         8) Alterar senha");
        System.out.println(" 9) Meus empréstimos");
        if (currentUser.isAdmin()) {
            System.out.println("--- administrador ---");
            System.out.println("10) Cadastrar item (entrada)  11) Consumir item     12) Excluir item");
            System.out.println("13) Atualizar item            14) Estoque mínimo    15) Aceitar solicitação");
            System.out.println("16) Recusar solicitação       17) Listar registros  18) Registros de um item");
            System.out.println("19) Listar usuários           20) Ativar usuário    21) Desativar usuário");
            System.out.println("22) Alterar perfil            23) Resumo            24) Lotes vencendo");
            System.out.println("25) Curva ABC");
            System.out.println("--- patrimônio ---");
            System.out.println("30) Cadastrar bem             31) Listar bens       32) Emprestar bem");
            System.out.println("33) Devolver bem              34) Status do bem     35) Empréstimos atrasados");
            System.out.println("--- kits ---");
            System.out.println("40) Criar kit                 41) Listar kits       42) Entregar kit");
            System.out.println("--- inventário ---");
            System.out.println("50) Abrir contagem            51) Fechar contagem   52) Aprovar contagem");
            System.out.println("53) Rejeitar contagem         54) Listar contagens");
        }
        System.out.println(" 0) Sair da conta");
        return prompt("> ");
    }

    private void handleUser(String option) {
        if (!currentUser.isAdmin() && option.length() > 1) {
            System.out.println("Opção inválida.");
            return;
        }
        switch (option) {
            case "1" -> print(itemService.findAllItems(prompt("Buscar (vazio = todos): ")));
            case "2" -> {
                ItemEntity item = itemService.findById(readLong("Id do item: "));
                System.out.println(item);
                for (var lot : item.getLots()) {
                    System.out.println("  lote: " + lot + (lot.isExpired(LocalDate.now()) ? " (VENCIDO)" : ""));
                }
                System.out.println("  criado por " + item.getCreatedBy().getEmail() + " em "
                        + item.getCreatedAt().withNano(0) + ", último registro: " + item.getLastRecord());
            }
            case "3" -> {
                RequestEntity request = requestService.create(currentUser, readLong("Id do item: "),
                        readInt("Quantidade: "), prompt("Descrição: "));
                System.out.println("Solicitação criada: " + request);
            }
            case "4" -> print(requestService.findAll(currentUser));
            case "5" -> print(requestService.findByStatus(currentUser,
                    RequestStatusEnum.valueOf(prompt("Status (PENDENTE/ACEITO/RECUSADO/CANCELADO): ").toUpperCase())));
            case "6" -> {
                requestService.cancel(readLong("Id da solicitação: "), currentUser);
                System.out.println("Solicitação cancelada.");
            }
            case "7" -> {
                userService.updateUserName(currentUser, prompt("Novo nome: "));
                System.out.println("Nome atualizado.");
            }
            case "8" -> {
                userService.updatePassword(prompt("Senha atual: "), prompt("Nova senha: "),
                        prompt("Confirme a nova senha: "), currentUser.getId());
                System.out.println("Senha atualizada.");
            }
            case "9" -> print(loanService.findByUser(currentUser));
            case "10" -> {
                RecordEntity record = operationService.toRegister(prompt("Nome: "), readInt("Quantidade: "),
                        readInt("Estoque mínimo: "), prompt("Tipo unitário (ex.: unidade, caixa): "),
                        readOptionalLong("Código patrimonial (vazio = sem código): "),
                        readCents("Custo unitário em R$ (ex.: 12,50): "),
                        readOptionalDate("Validade do lote AAAA-MM-DD (vazio = sem validade): "), currentUser);
                System.out.println("Registro: " + record);
            }
            case "11" -> {
                ItemEntity item = itemService.findById(readLong("Id do item: "));
                boolean alert = operationService.toConsume(currentUser, item.getId(), readInt("Quantidade: "));
                System.out.println("Registro: " + item.getLastRecord());
                printLowStockAlert(item, alert);
            }
            case "12" -> System.out.println("Registro: " + operationService.toDelete(readLong("Id do item: "),
                    currentUser));
            case "13" -> {
                long id = readLong("Id do item: ");
                System.out.println("(deixe vazio para não alterar)");
                ItemEntity item = itemService.updateItem(id, prompt("Nome: "), prompt("Tipo: "),
                        readOptionalLong("Código patrimonial: "), readOptionalInt("Estoque mínimo: "),
                        readOptionalCents("Custo unitário em R$: "));
                System.out.println("Atualizado: " + item);
            }
            case "14" -> {
                ItemEntity item = itemService.findById(readLong("Id do item: "));
                boolean alert = itemService.updateMinimumStockLevel(item.getId(), readInt("Estoque mínimo: "));
                System.out.println("Estoque mínimo atualizado.");
                printLowStockAlert(item, alert);
            }
            case "15" -> {
                RequestEntity request = requestService.findById(readLong("Id da solicitação: "), currentUser);
                boolean alert = requestService.accept(request.getId(), readOptional("Comentário: "), currentUser);
                System.out.println("Solicitação aceita.");
                printLowStockAlert(request.getItem(), alert);
            }
            case "16" -> {
                requestService.decline(readLong("Id da solicitação: "), readOptional("Comentário: "), currentUser);
                System.out.println("Solicitação recusada.");
            }
            case "17" -> print(recordService.findAll(prompt("Buscar por item (vazio = todos): ")));
            case "18" -> print(recordService.findByItem(readLong("Id do item: ")));
            case "19" -> print(userService.findAll(prompt("Buscar (vazio = todos): ")));
            case "20" -> {
                userService.activateUser(readLong("Id do usuário: "));
                System.out.println("Usuário ativado.");
            }
            case "21" -> {
                userService.disableUser(readLong("Id do usuário: "));
                System.out.println("Usuário desativado.");
            }
            case "22" -> {
                userService.updateRole(prompt("E-mail: "),
                        Role.valueOf(prompt("Perfil (ADMIN/USER): ").toUpperCase().replace("ROLE_", "")));
                System.out.println("Perfil atualizado.");
            }
            case "23" -> {
                System.out.println("Solicitações pendentes: " + requestService.countByStatus(RequestStatusEnum.PENDENTE));
                System.out.println("Solicitações aceitas:   " + requestService.countByStatus(RequestStatusEnum.ACEITO));
                System.out.println("Solicitações recusadas: " + requestService.countByStatus(RequestStatusEnum.RECUSADO));
                System.out.println("Itens cadastrados:      " + itemService.count());
                System.out.println("Unidades disponíveis:   " + itemService.sumAvailableItemsQuantity());
                System.out.println("Usuários:               " + userService.count());
            }
            case "24" -> {
                int days = readInt("Vencendo em até quantos dias? ");
                for (ItemEntity item : itemService.findWithLotsExpiringUntil(LocalDate.now().plusDays(days))) {
                    System.out.println(item);
                    for (var lot : item.getLots()) {
                        System.out.println("  lote: " + lot + (lot.isExpired(LocalDate.now()) ? " (VENCIDO)" : ""));
                    }
                }
            }
            case "25" -> {
                for (AbcCurve.Row row : AbcCurve.report(itemService.findAllItems(null), recordService.findAll(null))) {
                    System.out.println(row.curveClass() + "  " + money(row.consumedValueCents()) + "  " + row.item().getName());
                }
            }
            case "30" -> System.out.println("Bem cadastrado: "
                    + loanService.registerAsset(prompt("Nome: "), readLong("Tombamento: ")));
            case "31" -> print(loanService.findAllAssets(prompt("Buscar (vazio = todos): ")));
            case "32" -> {
                long assetId = readLong("Id do bem: ");
                UserEntity user = userService.findByEmail(prompt("E-mail de quem vai pegar: "));
                System.out.println("Empréstimo: " + loanService.lend(assetId, user,
                        readInt("Prazo em dias (1-" + LoanService.MAX_LOAN_DAYS + "): "), LocalDate.now(), currentUser));
            }
            case "33" -> {
                var loan = loanService.giveBack(readLong("Id do bem: "), LocalDate.now());
                System.out.println("Devolvido" + (loan.wasReturnedLate() ? " COM ATRASO" : "") + ": " + loan);
            }
            case "34" -> {
                loanService.changeAssetStatus(readLong("Id do bem: "),
                        AssetStatusEnum.valueOf(prompt("Novo status (DISPONIVEL/EM_MANUTENCAO/BAIXADO): ").toUpperCase()));
                System.out.println("Status atualizado.");
            }
            case "35" -> print(loanService.findOverdue(LocalDate.now()));
            case "40" -> {
                String name = prompt("Nome do kit: ");
                String[] parts = prompt("Itens como id:qtd separados por vírgula (ex.: 1:2, 3:1): ").split(",");
                long[] itemIds = new long[parts.length];
                int[] quantities = new int[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    String[] pair = parts[i].trim().split(":");
                    if (pair.length != 2) {
                        throw new IllegalArgumentException();
                    }
                    itemIds[i] = Long.parseLong(pair[0].trim());
                    quantities[i] = Integer.parseInt(pair[1].trim());
                }
                System.out.println("Kit criado: " + kitService.create(name, itemIds, quantities));
            }
            case "41" -> print(kitService.findAll());
            case "42" -> {
                List<ItemEntity> lowStock = kitService.deliver(readLong("Id do kit: "),
                        readInt("Quantos kits: "), currentUser);
                System.out.println("Kit entregue.");
                for (ItemEntity item : lowStock) {
                    printLowStockAlert(item, true);
                }
            }
            case "50" -> System.out.println("Contagem aberta (item congelado): "
                    + inventoryService.open(readLong("Id do item: "), currentUser));
            case "51" -> {
                boolean applied = inventoryService.close(readLong("Id da contagem: "), readInt("Quantidade contada: "),
                        readOptional("Justificativa (obrigatória se divergir mais de "
                                + InventoryService.TOLERANCE_PERCENT + "%): "), currentUser);
                System.out.println(applied ? "Contagem concluída e estoque ajustado."
                        : "Divergência alta: aguardando aprovação de outro administrador.");
            }
            case "52" -> {
                inventoryService.approve(readLong("Id da contagem: "), currentUser);
                System.out.println("Contagem aprovada e estoque ajustado.");
            }
            case "53" -> {
                inventoryService.reject(readLong("Id da contagem: "), currentUser);
                System.out.println("Contagem rejeitada; item liberado sem ajuste.");
            }
            case "54" -> print(inventoryService.findAll());
            case "0" -> {
                System.out.println("Até logo, " + currentUser.getName() + ".");
                currentUser = null;
            }
            default -> System.out.println("Opção inválida.");
        }
    }

    // --- leitura de entrada ---

    private String prompt(String label) {
        System.out.print(label);
        return in.hasNextLine() ? in.nextLine().trim() : null;
    }

    private String readOptional(String label) {
        String value = prompt(label);
        return value == null || value.isEmpty() ? null : value;
    }

    private int readInt(String label) {
        return Integer.parseInt(prompt(label));
    }

    private long readLong(String label) {
        return Long.parseLong(prompt(label));
    }

    private Integer readOptionalInt(String label) {
        String value = readOptional(label);
        return value == null ? null : Integer.valueOf(value);
    }

    private Long readOptionalLong(String label) {
        String value = readOptional(label);
        return value == null ? null : Long.valueOf(value);
    }

    /** "12,50" ou "12.50" -> 1250 centavos. */
    private long readCents(String label) {
        return new BigDecimal(prompt(label).replace(',', '.')).movePointRight(2).longValueExact();
    }

    private Long readOptionalCents(String label) {
        String value = readOptional(label);
        return value == null ? null : new BigDecimal(value.replace(',', '.')).movePointRight(2).longValueExact();
    }

    private LocalDate readOptionalDate(String label) {
        String value = readOptional(label);
        return value == null ? null : LocalDate.parse(value);
    }

    private static String money(long cents) {
        return String.format("R$ %d,%02d", cents / 100, cents % 100);
    }

    private static void printLowStockAlert(ItemEntity item, boolean alert) {
        if (alert) {
            System.out.println("*** AVISO: estoque baixo de " + item.getName() + ": " + item.getQuantity()
                    + " unidade(s), mínimo é " + item.getMinimumStockLevel() + " ***");
        }
    }

    private static void print(List<?> list) {
        if (list.isEmpty()) {
            System.out.println("(nenhum resultado)");
        }
        for (Object element : list) {
            System.out.println(element);
        }
    }
}
