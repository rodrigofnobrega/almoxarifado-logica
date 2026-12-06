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

`-specspath specs` é obrigatório: `specs/` traz a especificação de `LocalDateTime.now()`, `Normalizer.normalize()`,
`HexFormat` e `Pattern.matches()`, que o OpenJML não tem. Sem ela, os métodos que criam ou atualizam itens, a busca
textual, o hash de senha e a validação de e-mail falham.

O ESC do projeto inteiro demora mais de 15 minutos. Para verificar só os métodos anotados:

```
openjml -esc -progress -timeout=60 -specspath specs -sourcepath src \
  -method=createItem,validateNewItem,requireSameNameForCode,isBlank,findById,findByIdOrNull,findByName,findByCode,isLowStock,count,sumAvailableItemsQuantity,increaseQuantity,decreaseQuantity,consume,restock,findForRegister,findByNameOrNull,findByCodeOrNull,setLastRecord,getLastRecord,ItemEntity,setAssetCode,setUpdatedAt,getId,updateMinimumStockLevel,requireNonNegativeMinimum,requireFound,setMinimumStockLevel,getMinimumStockLevel,deleteOrConsumeItem,updateItem,validateUpdateValues,requireNoOtherWithCode,setName,setType,ItemNotActiveException,NotAvailableQuantityException,normalize,matchesAllTokens,findAllItems \
  src/almoxarifado/service/ItemService.java src/almoxarifado/service/Search.java src/almoxarifado/model/ItemEntity.java \
  src/almoxarifado/exception/ItemNotActiveException.java src/almoxarifado/exception/NotAvailableQuantityException.java
```

Para `RecordService`:

```
openjml -esc -progress -timeout=60 -specspath specs -sourcepath src \
  -method=save,RecordEntity,findById,findByIdOrNull,getId,findByItem,getItem,findByUser,getUser,getEmail,findAll \
  src/almoxarifado/service/RecordService.java src/almoxarifado/model/RecordEntity.java src/almoxarifado/model/UserEntity.java
```

Para `OperationService`:

```
openjml -esc -progress -timeout=60 -specspath specs -sourcepath src \
  -method=OperationService,toDelete,toConsume,toRegister \
  src/almoxarifado/service/OperationService.java
```

Para `UserService`:

```
openjml -esc -progress -timeout=60 -specspath specs -sourcepath src \
  -method=count,updateUserName,setName,findByEmailOrNull,findByEmail,findByIdOrNull,findById,requireFound,updateRole,setRole,disableUser,isActive,setActive,activateUser,findAllByRole,getRole,findAll,getName,hash,authenticate,requireActiveUser,getPasswordHash,PasswordInvalidException,UnauthorizedAccessException,updatePassword,validateNewPassword,requireCurrentPassword,setPasswordHash,save,validateNewUser,requireNewEmail,UserEntity \
  src/almoxarifado/service/UserService.java src/almoxarifado/model/UserEntity.java \
  src/almoxarifado/exception/PasswordInvalidException.java src/almoxarifado/exception/UnauthorizedAccessException.java
```

Para `RequestService`:

```
openjml -esc -progress -timeout=60 -specspath specs -sourcepath src \
  -method=RequestService,canView,isAdmin,getUser,countByStatus,getStatus,findByIdOrNull,getId,findById,requireVisible,findAll,findByItem,getItem,findByStatus,validateStatus,ModifyStatusException,update,setStatus,setAdminComment,setUpdatedAt,setDecidedBy,cancel,decline,create,validateNewRequest,RequestEntity,accept,getQuantity \
  src/almoxarifado/service/RequestService.java src/almoxarifado/model/RequestEntity.java \
  src/almoxarifado/model/UserEntity.java src/almoxarifado/exception/ModifyStatusException.java
```

Os comandos acima não checam viabilidade, para a verificação ser mais rápida. Para checar também se algum caso do
contrato é inviável (o que deixaria a prova vácua), acrescente `-checkFeasibility=all`. A verificação fica bem mais
lenta (`toRegister` sozinho passa de 15 minutos), e a checagem de viabilidade de `Search.isBlank`,
`ItemService.findAllItems` e `RecordService.findAll` pode terminar em TIMEOUT, mesmo com a prova em si passando.
