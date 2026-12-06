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

## Compilar e executar

```
javac --release 17 -d out $(find src test -name '*.java')
java -cp out almoxarifado.cli.Main      # admin padrão: admin@gmail.com / admin
java -ea -cp out SelfCheck              # deve imprimir "SelfCheck OK"
```

## OpenJML

```
openjml -esc -specspath specs $(find src -name '*.java')   # verificação estática
openjml -rac -d out-rac $(find src -name '*.java') && java -cp out-rac:$OPENJML/jmlruntime.jar almoxarifado.cli.Main
```

`-specspath specs` é obrigatório: `specs/` traz a especificação de `LocalDateTime.now()` e `Normalizer.normalize()`,
que o OpenJML não tem. Sem ela, os métodos que criam ou atualizam itens e a busca textual falham.

O ESC do projeto inteiro demora mais de 15 minutos. Para verificar só os métodos anotados:

```
openjml -esc -progress -timeout=60 -checkFeasibility=all -specspath specs -sourcepath src \
  -method=createItem,validateNewItem,requireSameNameForCode,isBlank,findById,findByIdOrNull,findByName,findByCode,isLowStock,count,sumAvailableItemsQuantity,increaseQuantity,decreaseQuantity,consume,restock,findForRegister,findByNameOrNull,findByCodeOrNull,setLastRecord,getLastRecord,ItemEntity,setAssetCode,setUpdatedAt,getId,updateMinimumStockLevel,requireNonNegativeMinimum,requireFound,setMinimumStockLevel,getMinimumStockLevel,deleteOrConsumeItem,updateItem,validateUpdateValues,requireNoOtherWithCode,setName,setType,ItemNotActiveException,NotAvailableQuantityException,normalize,matchesAllTokens,findAllItems \
  src/almoxarifado/service/ItemService.java src/almoxarifado/service/Search.java src/almoxarifado/model/ItemEntity.java \
  src/almoxarifado/exception/ItemNotActiveException.java src/almoxarifado/exception/NotAvailableQuantityException.java
```

Com `-checkFeasibility=all`, `Search.isBlank` e `ItemService.findAllItems` terminam em TIMEOUT: a especificação de
`Normalizer` deixa a checagem de viabilidade lenta demais. A prova em si passa (sem `-checkFeasibility` cada uma é
válida em menos de 1 s).

Para `RecordService`:

```
openjml -esc -progress -timeout=60 -checkFeasibility=all -specspath specs -sourcepath src \
  -method=save,RecordEntity,findById,findByIdOrNull,getId,findByItem,getItem,findByUser,getUser,getEmail,findAll \
  src/almoxarifado/service/RecordService.java src/almoxarifado/model/RecordEntity.java src/almoxarifado/model/UserEntity.java
```

Como em `findAllItems`, a checagem de viabilidade de `RecordService.findAll` termina em TIMEOUT, mesmo com
`-timeout=600`. A prova em si passa (sem `-checkFeasibility` é válida em menos de 1 s).

Para `OperationService`:

```
openjml -esc -progress -timeout=60 -specspath specs -sourcepath src \
  -method=OperationService,toDelete,toConsume,toRegister \
  src/almoxarifado/service/OperationService.java
```

Sem `-checkFeasibility=all`, para a verificação ser mais rápida.
