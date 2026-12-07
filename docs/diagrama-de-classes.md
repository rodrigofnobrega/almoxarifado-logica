# Diagrama de classes

O diagrama mostra `getId()` na interface que declara seu contrato. Os demais getters, os setters, `toString` e os métodos privados de validação dos serviços foram omitidos.

```mermaid
classDiagram
    direction TB

    namespace cli {
        class Main {
            ~String ADMIN_EMAIL$
            ~String ADMIN_PASSWORD$
            -Scanner in
            -UserEntity currentUser
            +main(String[] args)$
        }
    }

    namespace service {
        class UserService {
            -String EMAIL_REGEX$
            -int MIN_PASSWORD_LENGTH$
            -List~UserEntity~ users
            -long nextId
            +save(String name, String email, String password) UserEntity
            +authenticate(String email, String password) UserEntity
            +findById(long id) UserEntity
            +findByEmail(String email) UserEntity
            +findAll(String searchQuery) List~UserEntity~
            +findAllByRole(Role role) List~UserEntity~
            +updatePassword(String currentPassword, String newPassword, String confirmPassword, long id)
            +disableUser(long id)
            +activateUser(long id)
            +updateRole(String email, Role role)
            +updateUserName(UserEntity user, String name)
            +count() int
        }

        class ItemService {
            -List~ItemEntity~ items
            -long nextId
            +findAllItems(String searchQuery) List~ItemEntity~
            +findById(long id) ItemEntity
            +findByName(String name) ItemEntity
            +findByCode(long assetCode) ItemEntity
            +createItem(String name, int quantity, int minimumStockLevel, String type, Long assetCode, UserEntity createdBy) ItemEntity
            +findForRegister(String name, int quantity, int minimumStockLevel, String type, Long assetCode) ItemEntity
            +setLastRecord(ItemEntity item, RecordEntity record)
            +updateItem(long id, String name, String type, Long assetCode, Integer minimumStockLevel) ItemEntity
            +updateItem(long id, String name, String type, Long assetCode, boolean hasMinimumStockLevel, int minimumStockLevel) ItemEntity
            +deleteOrConsumeItem(long id, int quantity) boolean
            +updateMinimumStockLevel(long id, int minimumStockLevel) boolean
            +isLowStock(ItemEntity item) boolean
            +count() int
            +sumAvailableItemsQuantity() long
        }

        class RecordService {
            -List~RecordEntity~ records
            -long nextId
            +save(UserEntity user, ItemEntity item, int quantity, RecordOperationEnum operation) RecordEntity
            +findAll(String searchQuery) List~RecordEntity~
            +findById(long id) RecordEntity
            +findByItem(long itemId) List~RecordEntity~
            +findByUser(long userId) List~RecordEntity~
        }

        class OperationService {
            -ItemService itemService
            -RecordService recordService
            +OperationService(ItemService itemService, RecordService recordService)
            +toConsume(UserEntity user, long itemId, int quantity) boolean
            ~consumeItem(UserEntity user, ItemEntity target, int quantity) boolean
            +toRegister(String name, int quantity, int minimumStockLevel, String type, Long assetCode, UserEntity user) RecordEntity
            +toDelete(long itemId, UserEntity user) RecordEntity
        }

        class RequestService {
            -List~RequestEntity~ requests
            -long nextId
            -ItemService itemService
            -OperationService operationService
            +RequestService(ItemService itemService, OperationService operationService)
            +create(UserEntity user, long itemId, int quantity, String description) RequestEntity
            +accept(long id, String adminComment, UserEntity admin) boolean
            +decline(long id, String adminComment, UserEntity admin)
            +cancel(long id, UserEntity user)
            +findAll(UserEntity viewer) List~RequestEntity~
            +findByStatus(UserEntity viewer, RequestStatusEnum status) List~RequestEntity~
            +findByItem(UserEntity viewer, long itemId) List~RequestEntity~
            +findById(long id, UserEntity viewer) RequestEntity
            +countByStatus(RequestStatusEnum status) int
        }

        class Search {
            <<utility>>
            ~normalize(String text)$ String
            ~matchesAllTokens(String text, String query)$ boolean
            ~isBlank(String text)$ boolean
        }
    }

    namespace model {
        class Identifiable {
            <<interface>>
            +getId() long
        }

        class UserEntity {
            -long id
            -String name
            -String email
            -String passwordHash
            -boolean active
            -Role role
            +UserEntity(long id, String name, String email, String passwordHash, Role role)
            +isAdmin() boolean
        }

        class ItemEntity {
            -long id
            -String name
            -long assetCode
            -boolean hasAssetCode
            -int quantity
            -int minimumStockLevel
            -String type
            -LocalDateTime createdAt
            -LocalDateTime updatedAt
            -boolean available
            -UserEntity createdBy
            -RecordEntity lastRecord
            +ItemEntity(long id, String name, Long assetCode, int quantity, int minimumStockLevel, String type, UserEntity createdBy)
            +increaseQuantity(int amount)
            +restock(int amount)
            +decreaseQuantity(int amount)
            +consume(int amount) boolean
        }

        class RecordEntity {
            -long id
            -UserEntity user
            -ItemEntity item
            -int quantity
            -RecordOperationEnum operation
            -LocalDateTime date
            +RecordEntity(long id, UserEntity user, ItemEntity item, int quantity, RecordOperationEnum operation)
        }

        class RequestEntity {
            -long id
            -RequestStatusEnum status
            -String description
            -LocalDateTime createdAt
            -LocalDateTime updatedAt
            -int quantity
            -String adminComment
            -UserEntity user
            -ItemEntity item
            -UserEntity decidedBy
            +RequestEntity(long id, RequestStatusEnum status, String description, int quantity, UserEntity user, ItemEntity item)
            +update(RequestStatusEnum status, String adminComment, UserEntity decidedBy)
            +validateStatus(RequestStatusEnum status)
        }

        class Role {
            <<enumeration>>
            ADMIN
            USER
        }

        class RecordOperationEnum {
            <<enumeration>>
            CADASTRO
            CONSUMO
            EXCLUSAO
        }

        class RequestStatusEnum {
            <<enumeration>>
            ACEITO
            RECUSADO
            PENDENTE
            CANCELADO
        }
    }

    namespace exception {
        class EntityNotFoundException
        class ItemNotActiveException
        class ModifyStatusException
        class NotAvailableQuantityException
        class OperationErrorException
        class PasswordInvalidException
        class UnauthorizedAccessException
    }

    class RuntimeException {
        <<Java>>
    }

    Main *-- "1" UserService
    Main *-- "1" ItemService
    Main *-- "1" RecordService
    Main *-- "1" OperationService
    Main *-- "1" RequestService
    Main --> "0..1" UserEntity : currentUser

    OperationService --> "1" ItemService
    OperationService --> "1" RecordService
    RequestService --> "1" ItemService
    RequestService --> "1" OperationService

    UserService o-- "*" UserEntity : users
    ItemService o-- "*" ItemEntity : items
    RecordService o-- "*" RecordEntity : records
    RequestService o-- "*" RequestEntity : requests

    UserService ..> Search
    ItemService ..> Search
    RecordService ..> Search
    RequestService ..> Search

    UserEntity ..|> Identifiable
    RecordEntity ..|> Identifiable
    ItemEntity ..|> Identifiable
    RequestEntity ..|> Identifiable

    UserEntity --> "1" Role : role
    ItemEntity --> "1" UserEntity : createdBy
    ItemEntity --> "0..1" RecordEntity : lastRecord
    RecordEntity --> "1" UserEntity : user
    RecordEntity --> "1" ItemEntity : item
    RecordEntity --> "1" RecordOperationEnum : operation
    RequestEntity --> "1" UserEntity : user
    RequestEntity --> "0..1" UserEntity : decidedBy
    RequestEntity --> "1" ItemEntity : item
    RequestEntity --> "1" RequestStatusEnum : status

    RuntimeException <|-- EntityNotFoundException
    RuntimeException <|-- ItemNotActiveException
    RuntimeException <|-- ModifyStatusException
    RuntimeException <|-- NotAvailableQuantityException
    RuntimeException <|-- OperationErrorException
    RuntimeException <|-- PasswordInvalidException
    RuntimeException <|-- UnauthorizedAccessException
```
