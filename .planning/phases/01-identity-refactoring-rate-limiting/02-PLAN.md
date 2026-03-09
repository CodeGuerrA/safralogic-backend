---
plan: 2
name: AgriLibrary - Secure Identity Refactoring
wave: 2
depends_on: [1]
files_modified: [
    src/main/java/com/safralogic/backend/modules/agrilibrary/api/controller/AgriculturalLibraryController.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/api/dto/request/AgriculturalLibraryRequest.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/api/mapper/AgriculturalLibraryMapper.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/domain/entity/AgriculturalLibrary.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/facade/AgriculturalLibraryFacade.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/facade/AgriculturalLibraryFacadeImpl.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/service/CreateAgriculturalLibraryService.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/service/FindAgriculturalLibraryService.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/service/UpdateAgriculturalLibraryService.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/service/DeleteAgriculturalLibraryService.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/application/service/ListAgriculturalLibraryService.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/domain/port/FindAgriLibraryPort.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/adapter/AgriculturalLibraryPersistenceAdapter.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/repository/AgriculturalLibraryRepository.java,
    src/main/java/com/safralogic/backend/modules/agrilibrary/infrastructure/repository/entity/AgriculturalLibraryJpaEntity.java
]
files_created: []
autonomous: true
requirements: [FR-1.1]
---

# Plan 02: AgriLibrary - Secure Identity Refactoring

Refactor the Agricultural Library module to remove insecure identity parameters and use Spring Security's Authentication context.

## must_haves
- [ ] `userId` removed from `AgriculturalLibraryRequest` and Controller params.
- [ ] `AgriculturalLibrary` entity and JPA Entity updated to `String userId`.
- [ ] Controller methods use `Authentication` to get user identity.
- [ ] All layers (Facade, Service, Port, Repo) updated to support `String userId`.

## Tasks

<task id="1-02-01">
### Refactor Domain and Infrastructure Entities
- Update `AgriculturalLibrary` (Domain) `userId` type to `String`.
- Update `AgriculturalLibraryJpaEntity` (Infrastructure) `userId` type to `String`.
</task>

<task id="1-02-02">
### Update Repository and Adapters
- Change `AgriculturalLibraryRepository` method signatures to accept `String userId`.
- Update `AgriculturalLibraryPersistenceAdapter` to handle the `String` conversion.
- Update `FindAgriLibraryPort` and other agrilibrary ports.
</task>

<task id="1-02-03">
### Refactor Application Services and Facade
- Update all services in `agrilibrary.application.service` to use `String userId`.
- Update `AgriculturalLibraryFacade` interface and implementation.
</task>

<task id="1-02-04">
### Update API Layer (DTO, Mapper, Controller)
- Remove `userId` from `AgriculturalLibraryRequest`.
- Update `AgriculturalLibraryMapper` to map `String userId`.
- Refactor `AgriculturalLibraryController` to inject `Authentication` and remove `@RequestParam userId`.
</task>

## Verification

- **Automated**: `mvn test -Dtest=AgriculturalLibraryControllerTest` (stubs to be created in Wave 0).
- **Manual**: Create an item and list it, ensuring no `userId` is passed in request but data is still scoped.
