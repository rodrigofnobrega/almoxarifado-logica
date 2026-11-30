# Controle de Almoxarifado — CLI (Java puro)

Sistema genérico de controle de almoxarifado em linha de comando, sem Spring, Lombok, JPA ou banco,
feito para receber anotações JML (OpenJML). Os dados ficam em memória.

```
src/almoxarifado/model      entidades (ItemEntity, RecordEntity, RequestEntity, UserEntity) e enums
src/almoxarifado/service    regras de negócio (ItemService, OperationService, RequestService, ...)
src/almoxarifado/exception  exceções de negócio
src/almoxarifado/cli/Main   menu interativo (papel dos controllers + Spring Security)
test/SelfCheck              verificação das regras centrais com assert
```

## Regras principais (candidatas a especificação JML)

- **Lotes FEFO** (`ItemEntity`): o estoque é uma lista de lotes ordenada por validade (sem validade por último);
  a saída tira primeiro do lote que vence antes. `quantity == Σ lotes`, todo lote > 0.
- **Reserva** (`ItemEntity` + `RequestService`): solicitação pendente reserva unidades; aceitar consome a reserva,
  recusar/cancelar libera. `0 <= reserved <= quantity` e `reserved == Σ solicitações PENDENTES do item`.
- **Histórico como fonte da verdade** (`OperationService`): `quantity == Σ CADASTRO + Σ AJUSTE_ENTRADA − Σ CONSUMO
  − Σ EXCLUSAO − Σ AJUSTE_SAIDA`. A quantidade não é mais editável à mão.
- **Empréstimo patrimonial** (`AssetEntity`, `LoanService`): bem DISPONIVEL ⇄ EMPRESTADO / EM_MANUTENCAO, BAIXADO
  é final. `status == EMPRESTADO <=> currentLoan != null`. Empréstimo em atraso bloqueia novos empréstimos e
  solicitações.
- **Kits atômicos** (`KitService.deliver`): confere todos os componentes antes; se faltar um, nada muda.
- **Inventário** (`InventoryService`): abrir a contagem congela o item; divergência acima de 10% exige justificativa
  e aprovação de outro administrador (quem contou não aprova).
- **Curva ABC** (`AbcCurve.classify`): função pura sobre `long[]` ordenado; resultado monotônico (A..B..C).

## Compilar e executar

```
javac --release 17 -d out $(find src test -name '*.java')
java -cp out almoxarifado.cli.Main      # admin padrão: admin@gmail.com / admin
java -ea -cp out SelfCheck              # deve imprimir "SelfCheck OK"
```

## OpenJML

```
openjml -esc $(find src -name '*.java')   # verificação estática
openjml -rac -d out-rac $(find src -name '*.java') && java -cp out-rac:$OPENJML/jmlruntime.jar almoxarifado.cli.Main
```
