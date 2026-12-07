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

## Regra de cadastro por nome e por código

Cadastrar (`OperationService.toRegister`) um item que já existe faz reposição. A forma de achar o item muda conforme o
código patrimonial:

- **Sem código:** o nome tem que ser idêntico, inclusive nas maiúsculas. `"lápis"` sem código cria um item novo, separado
  de `"Lápis"`.
- **Com código:** o item é achado pelo código, e o nome só precisa coincidir ignorando maiúsculas (`equalsIgnoreCase`).
  `toRegister("lápis", 5, 3, "unidade", 100L, admin)` soma ao `"Lápis"` de código 100. Um nome diferente com o mesmo código
  é recusado com `OperationErrorException`.

A diferença foi mantida de propósito: o `SelfCheck` codifica essa regra. Esse caso é o único de `toRegister` que continua
como `behavior` no contrato, porque a especificação de `equalsIgnoreCase` no OpenJML só cobre `null` e a mesma
referência. Com ela, o ESC não consegue decidir se a comparação passa.

## OpenJML

### Demonstração da entrega

Na raiz do projeto, com OpenJML 21.0.29, execute a checagem de tipos dos fontes e a prova dos três pacotes de negócio:

```sh
openjml --check -sourcepath src -specspath specs $(find src -name '*.java')
openjml --esc -progress -timeout=60 -sourcepath src -specspath specs \
  $(find src/almoxarifado/model src/almoxarifado/service src/almoxarifado/exception -name '*.java')
```

Nesta entrega, o ESC validou 152 métodos. Pulou a declaração abstrata de `Identifiable.getId()`, os quatro `toString()` das entidades e a sobrecarga de `ItemService.updateItem` que recebe `Integer`. As quatro implementações de `getId()` e a sobrecarga de `updateItem` que recebe o mínimo como `int` foram verificadas.

Para a demonstração curta, prove o laço de busca e confira a linha `at program exit : OK`. Para repetir a checagem no fluxo de aprovação, use o segundo comando.

```sh
openjml --esc -progress --check-feasibility=exit -timeout=25 --timeout-method=60 \
  -sourcepath src -specspath specs -method=isBlank src/almoxarifado/service/Search.java
openjml --esc -progress --check-feasibility=exit -timeout=60 --timeout-method=120 \
  -sourcepath src -specspath specs -method=accept src/almoxarifado/service/RequestService.java
```

### Outras execuções

Para rodar o `SelfCheck` com RAC, use o OpenJML 21.0.29 e um JDK 21 para compilar as classes de apoio.
No Linux, com SDKMAN inicializado e `openjml` no `PATH`, execute na raiz do projeto. O exemplo usa o
JDK `21.0.2-open`. Para instalá-lo, use `sdk install java 21.0.2-open`. Se já tiver outro JDK 21,
substitua o identificador abaixo pelo que aparece como instalado em `sdk list java`.

```sh
OPENJML="$(dirname "$(readlink -f "$(command -v openjml)")")"
JDK21="$(sdk home java 21.0.2-open)"
"$JDK21/bin/javac" -version

rm -rf out-rac
"$OPENJML/openjml" -rac --rac-missing-model-field-rep=skip-quiet -specspath specs -sourcepath src -d out-rac \
  $(find src/almoxarifado/model src/almoxarifado/exception -name '*.java')
"$JDK21/bin/javac" --release 21 -cp "out-rac:$OPENJML/jmlruntime.jar" -d out-rac src/almoxarifado/model/Identifiable.java \
  $(find src/almoxarifado/service src/almoxarifado/cli test -name '*.java')
"$OPENJML/jdk/bin/java" -ea -cp "out-rac:$OPENJML/jmlruntime.jar" SelfCheck
```

A saída esperada é `SelfCheck OK`. Os invariantes, o `initially` e a `constraint` das entidades são checados durante a
execução. Se uma mutação tirar o `available = false` de `ItemEntity.decreaseQuantity`, a execução falha com
`JML invariant is false on leaving method ... decreaseQuantity`. Algumas partes ficam de fora do RAC:

- Os serviços não são instrumentados porque os contratos deles usam `.values`, o modelo de `List` que só existe no ESC.
  `Main` e `SelfCheck` também ficam de fora, porque o código instrumentado estoura o limite de tamanho de método da JVM.
- `Identifiable` é recompilada com `javac` puro. O RAC transforma o campo model `identifier` em um campo de instância
  na interface, e a JVM recusa a classe (`ClassFormatError`). Por isso o invariante `identifier >= 1` só é verificado
  pelo ESC.
- O `ensures standardThrowable(message)` das exceções usa `//-RAC@`, que o deixa ativo só fora do RAC. `standardThrowable`
  é um método model de `Throwable.jml` e não existe na classe real.
- `$OPENJML/jdk/bin/java` é a JVM que vem com o OpenJML. Outras versões de Java não trazem as classes internas de que
  `jmlruntime.jar` precisa.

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

Nas buscas com texto (`ItemService.findAllItems`, `RecordService.findAll` e `UserService.findAll`), o contrato garante
que o resultado é novo, não é maior que a lista e só contém elementos dela, mas não diz que eles batem com a busca.
O ESC trata `Search.matchesAllTokens` como função do heap e, depois de `result.add`, perde a ligação entre a chamada no
código e a chamada no contrato. Marcar o método como `no_state` não é aceito (ele chama métodos `pure` de `String`), e
`reads \nothing` não resolve o laço e não se prova, porque as especificações do JDK leem `\everything`.

## Materiais da apresentação

- [Slides em PDF](docs/apresentacao/almoxarifado-jml.pdf) e [fonte LaTeX](docs/apresentacao/main.tex). Para recompilar com o tema Terminal, execute `latexmk -xelatex main.tex` em `docs/apresentacao/`.
- [Diagrama de classes](docs/diagrama-de-classes.md) e [versão editável no draw.io](docs/diagrama-de-classes.drawio).
- [Planilha de quantitativos](Planilha_com_Quantitativos.xlsx). A linha 2 conta as anotações escritas em `src/`. A coluna de métodos inclui construtores e declarações com modificadores JML. A interface tem coluna própria, as sete subclasses são exceções que estendem `RuntimeException` e cada cláusula herdada é contada onde foi declarada. A coluna `pure` conta ocorrências literais de `pure`. Cada laço especificado conta uma vez.
