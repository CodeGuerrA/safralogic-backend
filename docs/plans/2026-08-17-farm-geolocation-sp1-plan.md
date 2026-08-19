# SP-1 — Coordenada da fazenda · Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Dar à fazenda uma coordenada própria e opcional, e fazer o módulo `weather` usá-la em vez de geocodificar o centro do município a cada avaliação de clima.

**Architecture:** Dois campos `Double` opcionais em `Farm` (domínio POJO) e `FarmJpaEntity`, um endpoint `PATCH` dedicado que não toca nos fluxos de criação existentes, e um ramo de fallback em `AssessOperationWeatherService` que preserva 100% do comportamento atual para fazendas sem coordenada. Sem PostGIS, sem dependência nova, sem mudança de infraestrutura.

**Tech Stack:** Java 21 · Spring Boot 3.5.8 · JPA/Hibernate (`ddl-auto=update`) · MapStruct · Lombok · JUnit 5 + Mockito · PostgreSQL 16

**Spec:** `docs/plans/2026-08-17-farm-geolocation-sp1-design.md`

## Global Constraints

- **Baseline obrigatório:** antes da Task 1, `./mvnw -B test` deve dar `Tests run: 179, Failures: 0, Errors: 0` e `BUILD SUCCESS`. Ao final, o total deve ser 179 + os testes novos, com zero falhas.
- **Coordenada é sempre opcional.** Nenhum campo novo pode ser `nullable = false`. Fazendas existentes e o fluxo de criação via IA (`ai/.../FarmTools.java`) não podem quebrar.
- **Não tocar** em `CreateFarmRequest`, `UpdateFarmRequest`, `CreateFarmDomainRequest`, `UpdateFarmDomainRequest`, `FarmCreationRequest` (IA) nem `FarmResponseDetails`. Estão fora do escopo por decisão registrada na spec (§3.2, §3.4, §3.7).
- **Nomes de teste:** padrão `methodUnderTest_state_result` — substantivo/conceito de domínio em **inglês**, verbo/resultado em **pt-BR**. Ex.: `updateLocation_latitudeOutOfRange_lancaIllegalArgument`.
  > ⚠️ Isto **diverge** dos testes já existentes no módulo (`should_update_farm_when_...`). É a regra explícita do CLAUDE.md e vence o padrão legado. **Não** refatorar os testes antigos — fora de escopo.
- **Identificadores em inglês**; pt-BR só em comentário, log, mensagem i18n e texto de UI.
- **Imports no topo**, nunca nome totalmente qualificado inline.
- **Commits:** os steps de commit deste plano **não** devem ser executados sem autorização explícita do Carlos. Deixe as mudanças no working tree e peça autorização.
- **Faixas válidas:** latitude `-90.0 .. 90.0`, longitude `-180.0 .. 180.0`.

---

## File Structure

```
src/main/java/com/safralogic/backend/modules/
├── farm/
│   ├── domain/
│   │   ├── entity/Farm.java                          [MOD] +latitude +longitude +updateLocation +hasLocation
│   │   ├── enums/FarmErrorCode.java                  [MOD] +FARM_LOCATION_UPDATE_FAILED
│   │   └── dto/request/UpdateFarmLocationDomainRequest.java   [NEW]
│   ├── application/
│   │   ├── service/UpdateFarmLocationService.java    [NEW]
│   │   └── facade/FarmModuleFacade{,Impl}.java       [MOD] +updateFarmLocation
│   ├── api/
│   │   ├── dto/request/UpdateFarmLocationRequest.java [NEW]
│   │   ├── dto/response/FarmResponse.java            [MOD] +latitude +longitude
│   │   └── controller/FarmController.java            [MOD] +PATCH /{id}/location
│   └── infrastructure/repository/entity/FarmJpaEntity.java  [MOD] +latitude +longitude
└── weather/application/service/AssessOperationWeatherService.java  [MOD] fallback

src/main/resources/messages.properties                [MOD] +2 chaves

src/test/java/com/safralogic/backend/modules/
├── farm/
│   ├── domain/entity/FarmTest.java                   [MOD] +4 testes
│   ├── application/service/UpdateFarmLocationServiceTest.java  [NEW]
│   ├── api/controller/FarmControllerTest.java        [MOD] +1 teste
│   └── fixture/FarmFixture.java                      [MOD] OBRIGATÓRIO — quebra compilação
└── weather/application/service/AssessOperationWeatherServiceTest.java  [NEW]
```

**Mappers não mudam.** `FarmPersistenceMapper` e `FarmApiMapper` mapeiam por nome; campos homônimos são resolvidos pelo MapStruct sem `@Mapping`. Verificado: `unmappedTargetPolicy` default é `WARN` e o `pom.xml` não sobrescreve.

---

### Task 1: Invariante de coordenada no domínio

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/farm/domain/entity/Farm.java`
- Test: `src/test/java/com/safralogic/backend/modules/farm/domain/entity/FarmTest.java`

**Interfaces:**
- Consumes: nada (primeira task)
- Produces: `Farm.getLatitude(): Double`, `Farm.getLongitude(): Double`, `Farm.updateLocation(Double, Double): void`, `Farm.hasLocation(): boolean`

**Por que a faixa mora aqui e não só na anotação do DTO:** a anotação protege o endpoint, não o invariante. A facade, o `FarmTools` da IA e qualquer teste chegam ao domínio sem passar pelo controller. `IllegalArgumentException` é o padrão do repo para invariante violado (`user/domain/entity/User.java:79`) e o `ValidationExceptionHandler:40` já a converte em **400**.

- [ ] **Step 1: Rodar o baseline**

```bash
./mvnw -B test > /tmp/baseline.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:.*Failures|BUILD" /tmp/baseline.log | tail -3
```

Esperado: `EXIT=0`, `Tests run: 179, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.

- [ ] **Step 2: Escrever os testes que falham**

Adicionar em `FarmTest.java` (mantendo os 3 testes existentes intactos):

```java
    @Test
    @DisplayName("Deve gravar latitude e longitude ao chamar updateLocation")
    void updateLocation_validCoordinates_gravaLatitudeLongitude() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act
        farm.updateLocation(-13.452134, -56.089201);

        // Assert
        assertEquals(-13.452134, farm.getLatitude());
        assertEquals(-56.089201, farm.getLongitude());
    }

    @Test
    @DisplayName("Deve reportar hasLocation=true quando as duas coordenadas existem")
    void hasLocation_bothCoordinatesPresent_retornaTrue() {
        // Arrange
        Farm farm = Farm.builder().latitude(-13.452134).longitude(-56.089201).build();

        // Assert
        assertTrue(farm.hasLocation());
    }

    @Test
    @DisplayName("Deve reportar hasLocation=false quando falta a latitude")
    void hasLocation_nullLatitude_retornaFalse() {
        // Arrange
        Farm farm = Farm.builder().longitude(-56.089201).build();

        // Assert
        assertFalse(farm.hasLocation());
    }

    @Test
    @DisplayName("Deve recusar latitude fora da faixa -90..90")
    void updateLocation_latitudeOutOfRange_lancaIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(91.0, -56.089201));
    }

    @Test
    @DisplayName("Deve recusar longitude fora da faixa -180..180")
    void updateLocation_longitudeOutOfRange_lancaIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(-13.452134, 181.0));
    }

    @Test
    @DisplayName("Deve recusar coordenada pela metade — latitude sem longitude")
    void updateLocation_nullLongitude_lancaIllegalArgument() {
        // Arrange
        Farm farm = Farm.builder().name("Fazenda Boa Vista").build();

        // Act & Assert
        assertThrows(IllegalArgumentException.class,
                () -> farm.updateLocation(-13.452134, null));
    }
```

Adicionar o import que falta no topo de `FarmTest.java`:

```java
import static org.junit.jupiter.api.Assertions.assertThrows;
```

- [ ] **Step 3: Rodar e confirmar que falha por compilação**

```bash
./mvnw -B test -Dtest=FarmTest > /tmp/t1.log 2>&1; echo "EXIT=$?"; grep -E "ERROR.*symbol|COMPILATION" /tmp/t1.log | head -5
```

Esperado: falha de compilação — `cannot find symbol: method updateLocation(double,double)`.

- [ ] **Step 4: Implementar no domínio**

Em `Farm.java`, adicionar os campos após `private Integer fieldCount;`:

```java
    // Coordenada geográfica da sede da fazenda (WGS 84). Opcional: null significa
    // "fazenda ainda não localizada" — o módulo weather cai no geocoding por cidade.
    private Double latitude;
    private Double longitude;
```

E os métodos de negócio, após `update(...)`:

```java
    /**
     * Define a coordenada geográfica da fazenda.
     * A faixa é invariante de domínio: vale para qualquer caminho de entrada
     * (API, facade, tools da IA), não só para o endpoint REST.
     *
     * @param latitude  latitude em graus decimais (-90..90)
     * @param longitude longitude em graus decimais (-180..180)
     * @throws IllegalArgumentException se algum valor for nulo ou fora da faixa
     */
    public void updateLocation(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException(
                    "Latitude e longitude devem ser informadas juntas.");
        }
        if (latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException(
                    "Latitude deve estar entre -90 e 90 graus.");
        }
        if (longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException(
                    "Longitude deve estar entre -180 e 180 graus.");
        }
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /**
     * Indica se a fazenda tem coordenada própria.
     * Coordenada pela metade não conta — as duas precisam estar presentes.
     */
    public boolean hasLocation() {
        return latitude != null && longitude != null;
    }
```

- [ ] **Step 5: Rodar e confirmar que passa**

```bash
./mvnw -B test -Dtest=FarmTest > /tmp/t1.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:" /tmp/t1.log | tail -2
```

Esperado: `EXIT=0`, `Tests run: 9, Failures: 0, Errors: 0` (3 antigos + 6 novos).

- [ ] **Step 6: Commit** *(só com autorização do Carlos)*

```bash
git add src/main/java/com/safralogic/backend/modules/farm/domain/entity/Farm.java src/test/java/com/safralogic/backend/modules/farm/domain/entity/FarmTest.java
git commit -m "feat(farm): guarda a coordenada da fazenda como invariante de dominio"
```

---

### Task 2: Persistência da coordenada

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/entity/FarmJpaEntity.java`
- Modify: `src/test/java/com/safralogic/backend/modules/farm/fixture/FarmFixture.java`
- Test: `src/test/java/com/safralogic/backend/modules/farm/infrastructure/repository/adapter/FarmPersistenceAdapterTest.java`

**Interfaces:**
- Consumes: `Farm.getLatitude()`, `Farm.getLongitude()` (Task 1)
- Produces: `FarmJpaEntity.getLatitude(): Double`, `FarmJpaEntity.getLongitude(): Double`; `FarmFixture.farmWithLocation(): Farm`

**Nota sobre o schema:** `ddl-auto=update` (`application.properties:8`) adiciona as duas colunas nullable no próximo boot. Coluna nullable **não** faz table rewrite nem toma `ACCESS EXCLUSIVE` — seria problema apenas com `NOT NULL`. Nenhuma extensão, nenhuma troca de imagem Docker.

- [ ] **Step 1: Escrever o teste de round-trip que falha**

Adicionar em `FarmPersistenceAdapterTest.java`:

```java
    @Test
    @DisplayName("Deve persistir e recuperar a coordenada da fazenda")
    void save_farmWithLocation_gravaERecuperaCoordenada() {
        // Arrange
        Farm farm = FarmFixture.farmWithLocation();

        // Act
        Farm saved = adapter.save(farm);

        // Assert
        assertEquals(-13.452134, saved.getLatitude());
        assertEquals(-56.089201, saved.getLongitude());
        assertTrue(saved.hasLocation());
    }
```

> Antes de rodar, conferir no arquivo o nome real do campo do adapter sob teste e o nome do método de gravação (`save`), e ajustar a chamada se divergir. Os imports de `assertEquals`/`assertTrue` já existem no arquivo ou devem ser adicionados.

- [ ] **Step 2: Adicionar a fixture**

Em `FarmFixture.java`, adicionar após `validFarmWithId()`:

```java
    /**
     * Retorna uma fazenda com coordenada geográfica preenchida.
     * Coordenada real de área agrícola em Mato Grosso.
     */
    public static Farm farmWithLocation() {
        return Farm.builder()
                .name("Fazenda Boa Vista")
                .city("Uberlândia")
                .state("MG")
                .producerId(1L)
                .active(true)
                .latitude(-13.452134)
                .longitude(-56.089201)
                .build();
    }
```

- [ ] **Step 3: Rodar e confirmar que falha**

```bash
./mvnw -B test -Dtest=FarmPersistenceAdapterTest > /tmp/t2.log 2>&1; echo "EXIT=$?"; grep -E "expected|ERROR.*symbol" /tmp/t2.log | head -5
```

Esperado: falha — a entidade JPA ainda não tem os campos, então a coordenada volta `null`.

- [ ] **Step 4: Implementar na entidade JPA**

Em `FarmJpaEntity.java`, adicionar após o campo `fieldCount`:

```java
    // Coordenada geográfica (WGS 84), opcional. Com ddl-auto=update o Hibernate
    // cria estas colunas como 'double precision' nullable — sem table rewrite.
    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;
```

- [ ] **Step 5: Rodar e confirmar que passa**

```bash
./mvnw -B test -Dtest=FarmPersistenceAdapterTest > /tmp/t2.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:" /tmp/t2.log | tail -2
```

Esperado: `EXIT=0`, todos os testes verdes.

- [ ] **Step 6: Confirmar que o MapStruct não reclamou**

```bash
grep -ci "unmapped target propert" /tmp/t2.log
```

Esperado: `0`. Se for maior que zero, o mapeamento por nome falhou — conferir se os nomes dos campos batem exatamente entre `Farm` e `FarmJpaEntity`.

- [ ] **Step 7: Commit** *(só com autorização do Carlos)*

```bash
git add src/main/java/com/safralogic/backend/modules/farm/infrastructure/repository/entity/FarmJpaEntity.java src/test/java/com/safralogic/backend/modules/farm/fixture/FarmFixture.java src/test/java/com/safralogic/backend/modules/farm/infrastructure/repository/adapter/FarmPersistenceAdapterTest.java
git commit -m "feat(farm): persiste latitude e longitude da fazenda"
```

---

### Task 3: Serviço de atualização de localização

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/farm/domain/dto/request/UpdateFarmLocationDomainRequest.java`
- Create: `src/main/java/com/safralogic/backend/modules/farm/application/service/UpdateFarmLocationService.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/domain/enums/FarmErrorCode.java`
- Modify: `src/main/resources/messages.properties`
- Test: `src/test/java/com/safralogic/backend/modules/farm/application/service/UpdateFarmLocationServiceTest.java`

**Interfaces:**
- Consumes: `Farm.updateLocation(Double, Double)` (Task 1); `FarmFindPort.findById(Long, String): Optional<Farm>`; `FarmUpdatePort.update(Farm): Farm`
- Produces: `UpdateFarmLocationService.execute(UpdateFarmLocationDomainRequest): Farm`; record `UpdateFarmLocationDomainRequest(Long id, Double latitude, Double longitude, String userId)`

**Isolamento por dono:** `findById(id, userId)` é o mesmo par que `UpdateFarmService` já usa. Fazenda de outro dono retorna `Optional.empty()` → `FarmNotFoundException` → 404, sem vazar existência.

- [ ] **Step 1: Criar o DTO de domínio**

Criar `UpdateFarmLocationDomainRequest.java`:

```java
package com.safralogic.backend.modules.farm.domain.dto.request;

/**
 * DOMAIN DTO: Dados necessários para atualizar a localização de uma fazenda.
 * Java puro — zero dependências de frameworks.
 */
public record UpdateFarmLocationDomainRequest(
                Long id,
                Double latitude,
                Double longitude,
                String userId) {
}
```

- [ ] **Step 2: Escrever o teste que falha**

Criar `UpdateFarmLocationServiceTest.java`:

```java
package com.safralogic.backend.modules.farm.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;

/**
 * Testes unitários para {@link UpdateFarmLocationService}.
 */
@ExtendWith(MockitoExtension.class)
class UpdateFarmLocationServiceTest {

    @Mock
    private FarmFindPort findPort;

    @Mock
    private FarmUpdatePort updatePort;

    @InjectMocks
    private UpdateFarmLocationService service;

    @Test
    @DisplayName("Deve gravar a coordenada quando a fazenda existe e é do usuário")
    void updateLocation_validCoordinates_gravaLatitudeLongitude() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        UpdateFarmLocationDomainRequest request =
                new UpdateFarmLocationDomainRequest(1L, -13.452134, -56.089201, "user-test");
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));
        when(updatePort.update(any(Farm.class))).thenAnswer(inv -> inv.getArgument(0));

        // Act
        Farm result = service.execute(request);

        // Assert
        assertEquals(-13.452134, result.getLatitude());
        assertEquals(-56.089201, result.getLongitude());
        assertTrue(result.hasLocation());
        verify(updatePort).update(farm);
    }

    @Test
    @DisplayName("Deve lançar 404 quando a fazenda é de outro dono")
    void updateLocation_otherOwnerFarm_lancaFarmNotFound() {
        // Arrange
        UpdateFarmLocationDomainRequest request =
                new UpdateFarmLocationDomainRequest(1L, -13.452134, -56.089201, "outro-user");
        when(findPort.findById(1L, "outro-user")).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(FarmNotFoundException.class, () -> service.execute(request));
        verify(updatePort, never()).update(any(Farm.class));
    }

    @Test
    @DisplayName("Deve recusar coordenada fora de faixa antes de persistir")
    void updateLocation_latitudeOutOfRange_lancaIllegalArgument() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        UpdateFarmLocationDomainRequest request =
                new UpdateFarmLocationDomainRequest(1L, 91.0, -56.089201, "user-test");
        when(findPort.findById(1L, "user-test")).thenReturn(Optional.of(farm));

        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> service.execute(request));
        verify(updatePort, never()).update(any(Farm.class));
    }
}
```

- [ ] **Step 3: Rodar e confirmar que falha**

```bash
./mvnw -B test -Dtest=UpdateFarmLocationServiceTest > /tmp/t3.log 2>&1; echo "EXIT=$?"; grep -E "ERROR.*symbol|COMPILATION" /tmp/t3.log | head -5
```

Esperado: falha de compilação — `UpdateFarmLocationService` não existe.

- [ ] **Step 4: Adicionar o código de erro**

Em `FarmErrorCode.java`, adicionar antes de `FARM_READ_FAILED`:

```java
    // erros de localizacao
    FARM_LOCATION_UPDATE_FAILED("farm.location.update.failed"),
```

Em `messages.properties`, adicionar após a linha 242 (bloco `farm.update.failed`), seguindo o padrão de duas chaves:

```properties
farm.location.update.failed=Erro ao atualizar localização da fazenda
farm.location.update.failed.detail=Não foi possível gravar a coordenada informada para a fazenda.
```

- [ ] **Step 5: Implementar o service**

Criar `UpdateFarmLocationService.java`:

```java
package com.safralogic.backend.modules.farm.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.farm.domain.port.FarmFindPort;
import com.safralogic.backend.modules.farm.domain.port.FarmUpdatePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por gravar a coordenada geográfica de uma fazenda.
 *
 * A faixa válida não é checada aqui: quem a garante é o próprio domínio
 * (Farm.updateLocation), para que o invariante valha em qualquer caminho de
 * entrada — API, facade ou tools da IA.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateFarmLocationService {

    private final FarmFindPort findPort;
    private final FarmUpdatePort updatePort;

    /**
     * Grava a localização de uma fazenda existente do usuário.
     *
     * @param request dados da localização
     * @return fazenda atualizada
     * @throws FarmNotFoundException    se a fazenda não existir, estiver inativa
     *                                  ou pertencer a outro usuário
     * @throws IllegalArgumentException se a coordenada for inválida
     */
    public Farm execute(UpdateFarmLocationDomainRequest request) {
        log.info("Iniciando atualizacao de localizacao: farmId={}, userId={}", request.id(), request.userId());

        Farm farm = findPort.findById(request.id(), request.userId())
                .orElseThrow(() -> new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada",
                        request.id()));

        // A coordenada em si nunca vai para o log: dado sensível de propriedade rural.
        farm.updateLocation(request.latitude(), request.longitude());
        Farm updatedFarm = updatePort.update(farm);

        log.info("Localizacao da fazenda atualizada: farmId={}", updatedFarm.getId());
        return updatedFarm;
    }
}
```

- [ ] **Step 6: Rodar e confirmar que passa**

```bash
./mvnw -B test -Dtest=UpdateFarmLocationServiceTest > /tmp/t3.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:" /tmp/t3.log | tail -2
```

Esperado: `EXIT=0`, `Tests run: 3, Failures: 0, Errors: 0`.

- [ ] **Step 7: Commit** *(só com autorização do Carlos)*

```bash
git add src/main/java/com/safralogic/backend/modules/farm/domain/dto/request/UpdateFarmLocationDomainRequest.java src/main/java/com/safralogic/backend/modules/farm/application/service/UpdateFarmLocationService.java src/main/java/com/safralogic/backend/modules/farm/domain/enums/FarmErrorCode.java src/main/resources/messages.properties src/test/java/com/safralogic/backend/modules/farm/application/service/UpdateFarmLocationServiceTest.java
git commit -m "feat(farm): grava a localizacao da fazenda pelo servico de aplicacao"
```

---

### Task 4: Endpoint e resposta da API

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/farm/api/dto/request/UpdateFarmLocationRequest.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/api/dto/response/FarmResponse.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacade.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/application/facade/FarmModuleFacadeImpl.java`
- Modify: `src/main/java/com/safralogic/backend/modules/farm/api/controller/FarmController.java`
- Modify: `src/test/java/com/safralogic/backend/modules/farm/fixture/FarmFixture.java` ← **quebra a compilação se esquecido**
- Test: `src/test/java/com/safralogic/backend/modules/farm/api/controller/FarmControllerTest.java`

**Interfaces:**
- Consumes: `UpdateFarmLocationService.execute(...)` (Task 3)
- Produces: `FarmModuleFacade.updateFarmLocation(UpdateFarmLocationDomainRequest): Farm`; `PATCH /api/v1/farms/{id}/location`

> ⚠️ **`FarmFixture.java:118` faz `new FarmResponse(...)` posicional com 8 argumentos.** Adicionar 2 componentes ao record **quebra a compilação de todo o módulo de teste** até essa chamada ser atualizada. Não é risco: é certeza. Fazer no mesmo passo.

> ⚠️ **Não** adicionar testes de faixa inválida em `FarmControllerTest`. Ele é `@ExtendWith(MockitoExtension.class)` com `@InjectMocks` — sem contexto Spring, a Bean Validation **não executa** e um teste esperando 400 receberia 200 (falso positivo). A faixa já é testada na Task 1, onde o invariante mora.

- [ ] **Step 1: Escrever o teste que falha**

Adicionar em `FarmControllerTest.java`:

```java
    @Test
    @DisplayName("Deve retornar 200 ao atualizar a localização da fazenda")
    void updateFarmLocation_validRequest_retorna200() {
        // Arrange
        UpdateFarmLocationRequest request = new UpdateFarmLocationRequest(-13.452134, -56.089201);
        Farm farm = FarmFixture.validFarmWithId();
        FarmResponse expected = FarmFixture.validResponse();

        when(jwt.getSubject()).thenReturn("user-test");
        when(facade.updateFarmLocation(any())).thenReturn(farm);
        when(mapper.toResponse(farm)).thenReturn(expected);

        // Act
        ResponseEntity<FarmResponse> result = controller.updateFarmLocation(1L, request, jwt);

        // Assert
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        verify(facade).updateFarmLocation(any());
    }
```

Adicionar o import no topo:

```java
import com.safralogic.backend.modules.farm.api.dto.request.UpdateFarmLocationRequest;
```

- [ ] **Step 2: Rodar e confirmar que falha**

```bash
./mvnw -B test -Dtest=FarmControllerTest > /tmp/t4.log 2>&1; echo "EXIT=$?"; grep -E "ERROR.*symbol|COMPILATION" /tmp/t4.log | head -5
```

Esperado: falha de compilação — `UpdateFarmLocationRequest` não existe.

- [ ] **Step 3: Criar o DTO de request**

Criar `UpdateFarmLocationRequest.java`:

```java
package com.safralogic.backend.modules.farm.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * DTO de requisição para gravar a localização geográfica de uma fazenda.
 * As duas coordenadas são obrigatórias juntas — coordenada pela metade não existe.
 */
public record UpdateFarmLocationRequest(

                @Schema(description = "Latitude em graus decimais (WGS 84)", example = "-13.452134") @NotNull(message = "A latitude é obrigatória") @DecimalMin(value = "-90.0", message = "A latitude deve estar entre -90 e 90 graus") @DecimalMax(value = "90.0", message = "A latitude deve estar entre -90 e 90 graus") Double latitude,

                @Schema(description = "Longitude em graus decimais (WGS 84)", example = "-56.089201") @NotNull(message = "A longitude é obrigatória") @DecimalMin(value = "-180.0", message = "A longitude deve estar entre -180 e 180 graus") @DecimalMax(value = "180.0", message = "A longitude deve estar entre -180 e 180 graus") Double longitude) {
}
```

- [ ] **Step 4: Expor a coordenada na resposta e corrigir a fixture**

Em `FarmResponse.java`, adicionar dois componentes antes de `createdAt`:

```java
        @Schema(description = "Latitude da fazenda em graus decimais", example = "-13.452134") Double latitude,

        @Schema(description = "Longitude da fazenda em graus decimais", example = "-56.089201") Double longitude,
```

Em `FarmFixture.java:118`, atualizar a chamada posicional (a ordem dos argumentos deve seguir exatamente a ordem dos componentes do record):

```java
    public static FarmResponse validResponse() {
        return new FarmResponse(
                1L,
                "Fazenda Boa Vista",
                "Uberlândia",
                "MG",
                1L,
                0,
                -13.452134,
                -56.089201,
                LocalDateTime.now(),
                null);
    }
```

- [ ] **Step 5: Expor na facade**

Em `FarmModuleFacade.java`, adicionar o método à interface:

```java
    /**
     * Grava a coordenada geográfica de uma fazenda.
     *
     * @param request dados da localização
     * @return fazenda atualizada
     */
    Farm updateFarmLocation(UpdateFarmLocationDomainRequest request);
```

Adicionar o import:

```java
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
```

Em `FarmModuleFacadeImpl.java`, adicionar o campo e a implementação:

```java
    private final UpdateFarmLocationService updateFarmLocationService;
```

```java
    @Override
    public Farm updateFarmLocation(UpdateFarmLocationDomainRequest request) {
        log.info("Facade: delegando atualizacao de localizacao: id={}, userId={}", request.id(), request.userId());
        return updateFarmLocationService.execute(request);
    }
```

Adicionar o import de `UpdateFarmLocationDomainRequest` (os services já entram pelo wildcard `application.service.*` existente).

- [ ] **Step 6: Adicionar o endpoint**

Em `FarmController.java`, adicionar após o método `updateFarm`:

```java
        @PatchMapping("/{id}/location")
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar localização da fazenda", description = "Grava a coordenada geográfica (WGS 84) da fazenda. Usada pelo módulo de clima para consultar a previsão do ponto real, em vez do centro do município.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Localização atualizada com sucesso", content = @Content(schema = @Schema(implementation = FarmResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Coordenada inválida ou fora da faixa", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Fazenda não encontrada", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<FarmResponse> updateFarmLocation(
                        @Parameter(description = "ID da fazenda", example = "1", required = true) @PathVariable Long id,
                        @RequestBody @Valid UpdateFarmLocationRequest request,
                        @AuthenticationPrincipal Jwt jwt) {

                String userId = jwt.getSubject();

                // A coordenada não vai para o log: dado sensível de propriedade rural.
                log.info("Recebida requisicao de atualizacao de localizacao: id={}, userId={}", id, userId);

                UpdateFarmLocationDomainRequest domainRequest = new UpdateFarmLocationDomainRequest(
                                id, request.latitude(), request.longitude(), userId);

                Farm updatedFarm = farmModuleFacade.updateFarmLocation(domainRequest);
                FarmResponse response = farmApiMapper.toResponse(updatedFarm);

                log.info("Localizacao da fazenda atualizada com sucesso: id={}", id);
                return ResponseEntity.ok(response);
        }
```

Adicionar os imports:

```java
import com.safralogic.backend.modules.farm.api.dto.request.UpdateFarmLocationRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmLocationDomainRequest;
```

- [ ] **Step 7: Rodar o módulo inteiro**

```bash
./mvnw -B test -Dtest='Farm*Test' > /tmp/t4.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:" /tmp/t4.log | tail -3
```

Esperado: `EXIT=0`, todos verdes.

- [ ] **Step 8: Commit** *(só com autorização do Carlos)*

```bash
git add src/main/java/com/safralogic/backend/modules/farm/api/ src/main/java/com/safralogic/backend/modules/farm/application/facade/ src/test/java/com/safralogic/backend/modules/farm/
git commit -m "feat(farm): expoe endpoint para marcar a localizacao da fazenda"
```

---

### Task 5: `weather` usa a coordenada real

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/weather/application/service/AssessOperationWeatherService.java`
- Create: `src/test/java/com/safralogic/backend/modules/weather/application/service/AssessOperationWeatherServiceTest.java`

**Interfaces:**
- Consumes: `Farm.hasLocation()`, `Farm.getLatitude()`, `Farm.getLongitude()` (Task 1)
- Produces: nada — última task

**Esta é a task que entrega o valor do SP-1.** O módulo `weather` **não tem nenhum teste hoje** (`find src/test -ipath '*weather*'` retorna vazio), então o arquivo de teste é novo e precisa mockar 5 colaboradores.

- [ ] **Step 1: Escrever o teste que falha**

Criar `AssessOperationWeatherServiceTest.java`:

```java
package com.safralogic.backend.modules.weather.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.farm.fixture.FarmFixture;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.weather.domain.model.Coordinates;
import com.safralogic.backend.modules.weather.domain.port.GeocodingPort;
import com.safralogic.backend.modules.weather.domain.port.WeatherForecastPort;
import com.safralogic.backend.modules.weather.domain.service.OperationWeatherRiskAnalyzer;

/**
 * Testes unitários para {@link AssessOperationWeatherService}.
 *
 * O foco é a origem da coordenada: fazenda localizada deve dispensar o
 * geocoding por cidade, que devolve o centro do município.
 */
@ExtendWith(MockitoExtension.class)
class AssessOperationWeatherServiceTest {

    @Mock
    private FieldModuleFacade fieldModuleFacade;

    @Mock
    private FarmModuleFacade farmModuleFacade;

    @Mock
    private GeocodingPort geocodingPort;

    @Mock
    private WeatherForecastPort weatherForecastPort;

    @Mock
    private OperationWeatherRiskAnalyzer riskAnalyzer;

    @InjectMocks
    private AssessOperationWeatherService service;

    @Test
    @DisplayName("Fazenda com coordenada não deve chamar o geocoding por cidade")
    void assessWeather_farmWithCoordinates_naoChamaGeocoding() {
        // Arrange
        Farm farm = FarmFixture.farmWithLocation();
        stubFieldAndFarm(farm);
        when(weatherForecastPort.findDailyForecast(any(Coordinates.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        // Act
        service.execute(1L, null, LocalDate.of(2026, 8, 20), "user-test");

        // Assert — o ganho principal do SP-1
        verify(geocodingPort, never()).findCoordinates(anyString(), anyString());
        verify(weatherForecastPort).findDailyForecast(
                eq(new Coordinates(-13.452134, -56.089201)), any(LocalDate.class));
    }

    @Test
    @DisplayName("Fazenda sem coordenada deve cair no geocoding por cidade")
    void assessWeather_farmWithoutCoordinates_usaGeocodingComoFallback() {
        // Arrange
        Farm farm = FarmFixture.validFarmWithId();
        stubFieldAndFarm(farm);
        when(geocodingPort.findCoordinates("Uberlândia", "MG"))
                .thenReturn(Optional.of(new Coordinates(-18.918, -48.277)));
        when(weatherForecastPort.findDailyForecast(any(Coordinates.class), any(LocalDate.class)))
                .thenReturn(Optional.empty());

        // Act
        service.execute(1L, null, LocalDate.of(2026, 8, 20), "user-test");

        // Assert — comportamento de hoje preservado
        verify(geocodingPort).findCoordinates("Uberlândia", "MG");
    }
}
```

> **Ajuste obrigatório antes de rodar:** o `stubFieldAndFarm(farm)` é um helper que você deve escrever conforme a assinatura real de `FieldModuleFacade.findFieldById(Long, String)` e do `Field` retornado (é preciso que `field.getFarmId()` devolva `1L`). Consultar `field/application/facade/FieldModuleFacade.java` e a `FieldFixture` existente em `src/test/java/com/safralogic/backend/modules/field/fixture/`. O segundo parâmetro de `execute` é um `OperationType` — usar o valor real do enum em vez de `null` se o `riskAnalyzer` for alcançado. Adicionar `import static org.mockito.ArgumentMatchers.eq;`.

- [ ] **Step 2: Rodar e confirmar que falha**

```bash
./mvnw -B test -Dtest=AssessOperationWeatherServiceTest > /tmp/t5.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:|Wanted but not invoked|never wanted" /tmp/t5.log | head -5
```

Esperado: `assessWeather_farmWithCoordinates_naoChamaGeocoding` falha — hoje o geocoding é sempre chamado.

- [ ] **Step 3: Implementar o fallback**

Em `AssessOperationWeatherService.java`, substituir o bloco que hoje faz o geocoding direto (linhas ~48-56) por uma chamada ao novo método privado, e adicionar o método:

```java
        Optional<Coordinates> coordinates = resolveCoordinates(farm);
        if (coordinates.isEmpty()) {
            log.warn("context=assessWeather, action=geocode, result=notFound, farmId={}, city={}, state={}",
                    farm.getId(), farm.getCity(), farm.getState());
            return OperationWeatherAssessment.unavailable(
                    "Não foi possível localizar %s/%s para consultar a previsão."
                            .formatted(farm.getCity(), farm.getState()));
        }
```

E, ao final da classe:

```java
    /**
     * Resolve a coordenada usada na consulta de previsão.
     *
     * A coordenada própria da fazenda tem precedência: o geocoding por cidade
     * devolve o CENTRO DO MUNICÍPIO, que em municípios grandes do agro pode ficar
     * dezenas de quilômetros do talhão — e chuva convectiva é local. O geocoding
     * permanece como fallback para fazendas ainda não localizadas.
     */
    private Optional<Coordinates> resolveCoordinates(Farm farm) {
        if (farm.hasLocation()) {
            return Optional.of(new Coordinates(farm.getLatitude(), farm.getLongitude()));
        }
        return geocodingPort.findCoordinates(farm.getCity(), farm.getState());
    }
```

- [ ] **Step 4: Rodar e confirmar que passa**

```bash
./mvnw -B test -Dtest=AssessOperationWeatherServiceTest > /tmp/t5.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:" /tmp/t5.log | tail -2
```

Esperado: `EXIT=0`, `Tests run: 2, Failures: 0, Errors: 0`.

- [ ] **Step 5: Rodar a suíte completa e comparar com o baseline**

```bash
./mvnw -B test > /tmp/final.log 2>&1; echo "EXIT=$?"; grep -E "Tests run:.*Failures|BUILD" /tmp/final.log | tail -3
```

Esperado: `EXIT=0`, `BUILD SUCCESS`, e `Tests run:` = **179 + 12** = 191, com `Failures: 0, Errors: 0`.
Se o total divergir de 191, contar quais testes novos entraram antes de seguir — divergência silenciosa esconde teste que não rodou.

- [ ] **Step 6: Commit** *(só com autorização do Carlos)*

```bash
git add src/main/java/com/safralogic/backend/modules/weather/ src/test/java/com/safralogic/backend/modules/weather/
git commit -m "fix(weather): usa a coordenada da fazenda em vez do centro do municipio"
```

---

## Fluxograma 3.B — ponta a ponta, com todos os desvios

```
━━━━━━━━━━━━ ATOR 1: AGRÔNOMO CADASTRA A FAZENDA ━━━━━━━━━━━━

Agrônomo cria a fazenda
   |
   +-- pela tela?  --> POST /api/v1/farms  (CreateFarmRequest: name, city, state, producerId)
   |
   +-- pelo chat?  --> FarmTools.createFarm (FarmCreationRequest: farmName, city, state, producerName)
   |
   v
CreateFarmService -> farms {latitude=NULL, longitude=NULL}
   |
   +-- NADA MUDA AQUI. Os dois fluxos de criação seguem intocados.
   |
   v
Farm.hasLocation() == false   -> estado "fazenda ainda não localizada"


━━━━━━━━━━━━ ATOR 2: AGRÔNOMO MARCA O PONTO ━━━━━━━━━━━━

Agrônomo abre a fazenda e marca o local (pin no mapa OU lat/lon do CAR)
   |
   v
PATCH /api/v1/farms/{id}/location   { "latitude": -13.452134, "longitude": -56.089201 }
   |
   +-- jwt ausente/inválido? --SIM--> 401 (SecurityConfig, nada novo)
   |
   +-- latitude ou longitude ausente? --SIM--> 400  @NotNull
   |
   +-- fora de -90..90 / -180..180?   --SIM--> 400  @DecimalMin/@DecimalMax
   |                                            -> ValidationExceptionHandler
   v
FarmController.updateFarmLocation -> UpdateFarmLocationDomainRequest
   |
   v
FarmModuleFacadeImpl.updateFarmLocation -> UpdateFarmLocationService.execute
   |
   +-- findPort.findById(id, userId) vazio? --SIM--> FarmNotFoundException -> 404
   |      ^                                            (fazenda inexistente, inativa
   |      |                                             OU DE OUTRO DONO — não vaza qual)
   |      +-- isolamento por dono: mesmo par (id,userId) do UpdateFarmService
   |
   v
Farm.updateLocation(lat, lon)   <- INVARIANTE DE DOMÍNIO
   |
   +-- valor nulo ou fora de faixa? --SIM--> IllegalArgumentException
   |                                            -> ValidationExceptionHandler:40 -> 400
   |                                            (defesa em profundidade: só dispara se
   |                                             a entrada NÃO veio pelo endpoint)
   v
FarmUpdatePort.update -> UPDATE farms SET latitude=..., longitude=...
   |
   v
200 OK + FarmResponse (agora com latitude/longitude)
   |
   v
Farm.hasLocation() == true


━━━━━━━━━━━━ ATOR 3: AGRÔNOMO AGENDA UMA OPERAÇÃO ━━━━━━━━━━━━

Agrônomo pede avaliação de clima para uma operação no talhão
   |
   v
AssessOperationWeatherService.execute(fieldId, type, date, userId)
   |
   +-- fieldModuleFacade.findFieldById -> Field   (inalterado)
   +-- farmModuleFacade.findFarmById   -> Farm    (inalterado)
   |
   v
resolveCoordinates(farm)          <- ÚNICO PONTO QUE MUDA NO weather
   |
   +-- farm.hasLocation()? --SIM--> Coordinates(farm.getLatitude(), farm.getLongitude())
   |                                   -> ZERO chamada HTTP
   |                                   -> previsão do PONTO REAL da fazenda
   |
   +------------------------NAO--> geocodingPort.findCoordinates(city, state)
                                      |
                                      +-- Open-Meteo fora do ar / UF desconhecida
                                      |   / cidade não encontrada? --SIM--> Optional.empty()
                                      |                                       |
                                      |                                       v
                                      |                            unavailable("Não foi possível
                                      |                            localizar %s/%s...")  -> como HOJE
                                      |
                                      +-- achou? --> Coordinates(centro do MUNICÍPIO)  -> como HOJE
   |
   v
weatherForecastPort.findDailyForecast(coordinates, date)
   |
   +-- sem previsão para a data? --SIM--> noForecast("Sem previsão disponível para %s")
   |
   v
riskAnalyzer.analyze(type, forecast) -> OperationWeatherAssessment.assessed(...)
   |
   v
Agrônomo vê o risco calculado no LUGAR CERTO


━━━━━━━━━━━━ O QUE NÃO MUDA ━━━━━━━━━━━━

CreateFarmRequest / UpdateFarmRequest          -> intocados
FarmCreationRequest (tools da IA)              -> intocado
FarmResponseDetails (o que a IA lista)         -> intocado (decisão §3.7)
GeocodingPort / OpenMeteoGeocodingAdapter      -> intocados
Coordinates / WeatherForecastPort              -> intocados
FarmPersistenceMapper / FarmApiMapper          -> intocados (MapStruct mapeia por nome)
Fazendas já cadastradas                        -> continuam funcionando pelo fallback
```

---

## Self-review

**1. Cobertura da spec:**

| Seção da spec | Task |
|---|---|
| §3.1 sem módulo separado | estrutura de arquivos (tudo dentro de `farm`) |
| §3.2 coordenada opcional | Task 2 (colunas nullable) + constraint global |
| §3.3 `Double`/`double precision` | Task 1 + Task 2 |
| §3.4 endpoint dedicado | Task 4 |
| §3.5 lat/lon juntas, sem remoção | Task 1 (`updateLocation_nullLongitude_lancaIllegalArgument`) |
| §3.6 invariante de domínio | Task 1 |
| §3.7 `FarmResponseDetails` fora | constraint global ("não tocar") |
| §3.8 direção da dependência | Task 5 (`weather` monta o próprio `Coordinates`) |
| §5 mudanças por arquivo | Tasks 1-5, incluindo `FarmFixture` |
| §6 testes | 12 testes distribuídos nas 5 tasks |
| §7 performance (sem N+1) | Task 2 (colunas escalares, sem associação nova) |
| §8 segurança (IDOR) | Task 3 (`updateLocation_otherOwnerFarm_lancaFarmNotFound`) |

Sem lacunas.

**2. Placeholders:** nenhum "TBD"/"implementar depois". Os três pontos que exigem conferência local (`FarmPersistenceAdapterTest`, o helper `stubFieldAndFarm`, o enum `OperationType`) estão marcados com instrução explícita de qual arquivo consultar — não são placeholders, são pontos onde eu não li o contrato e digo isso em vez de inventar assinatura.

**3. Consistência de tipos:** `updateLocation(Double, Double)` e `hasLocation()` usados de forma idêntica nas Tasks 1, 2, 3 e 5. `UpdateFarmLocationDomainRequest(Long, Double, Double, String)` idêntico nas Tasks 3 e 4. `Coordinates(double, double)` conforme `weather/domain/model/Coordinates.java:9`.

**Contagem esperada de testes:** 6 (Task 1) + 1 (Task 2) + 3 (Task 3) + 1 (Task 4) + 2 (Task 5) = **12 novos** → 179 + 12 = **191**.
