# SP-1 — Coordenada da fazenda (design)

**Data:** 2026-08-17
**Status:** aprovado em brainstorming, aguardando plano de implementação
**Escopo:** primeiro de três sub-projetos de geolocalização (SP-1 base · SP-2 geometria/PostGIS · SP-3 rastro de visita)

---

## 1. Problema

O módulo `weather` já consome geolocalização hoje — e consome um dado errado.

`weather/application/service/AssessOperationWeatherService.java:50`:

```java
Optional<Coordinates> coordinates = geocodingPort.findCoordinates(farm.getCity(), farm.getState());
```

`weather/infrastructure/external/openmeteo/OpenMeteoGeocodingAdapter.java:80` devolve:

```java
.map(result -> new Coordinates(result.latitude(), result.longitude()));
```

Essa coordenada é o **centro do município**, não a fazenda. Três consequências, todas em produção:

1. **Previsão do lugar errado.** A avaliação que decide "pode pulverizar amanhã?" usa a previsão do centro
   da cidade. Municípios do agro são grandes (Sorriso-MT ~9.300 km², Formosa do Rio Preto-BA ~16.000 km²)
   e chuva convectiva de verão é local. O risco de deriva ou lavagem calculado pode não corresponder ao talhão.
2. **Trabalho repetido.** Uma chamada HTTP externa a cada avaliação, para redescobrir um dado que nunca muda —
   a fazenda não se move. Contraria [[performance]] do vault ("eliminar trabalho desnecessário e repetido").
3. **Dependência externa no caminho crítico.** Open-Meteo fora do ar, nome de cidade ambíguo ou acentuação
   mal resolvida ⇒ `OperationWeatherAssessment.unavailable(...)` e o agrônomo fica sem avaliação nenhuma.

**Estado atual dos dados** (verificado por leitura direta):

| Entidade | Arquivo | Campos relevantes |
|---|---|---|
| `Farm` | `farm/domain/entity/Farm.java` | `name, city, state, producerId, userId, fieldCount, active` — **nenhuma coordenada** |
| `Field` | `field/.../FieldJpaEntity.java` | `identification, area (BigDecimal), currentCrop, soilType` — sem geometria |
| `Visit` | `visit/domain/entity/Visit.java` | 19 campos — **nenhuma coordenada** |

---

## 2. Objetivo e critério de pronto

Dar à fazenda uma coordenada própria, opcional, e fazer o `weather` usá-la quando existir.

**Pronto quando:**

- [ ] `Farm` e `FarmJpaEntity` têm `latitude`/`longitude` opcionais, persistidos e recuperados.
- [ ] Existe endpoint para informar e alterar a localização de uma fazenda.
- [ ] `AssessOperationWeatherService` usa a coordenada da fazenda quando ela existe, e **não** chama o geocoding nesse caso.
- [ ] Fazenda sem coordenada continua funcionando exatamente como hoje (geocoding por cidade/UF).
- [ ] Coordenada fora de faixa é rejeitada na borda com erro de validação.
- [ ] Fazenda de outro dono não pode ter a localização alterada.
- [ ] Suíte de testes verde, incluindo os 12 arquivos de teste já existentes do módulo `farm`.

**Fora de escopo (vai para SP-2/SP-3):** polígono, PostGIS, área derivada de geometria, GeoJSON, coordenada de visita.

---

## 3. Decisões de design

### 3.1 Não criar um módulo `geolocation` separado

Coordenada de fazenda é **atributo** da fazenda, não um agregado com ciclo de vida próprio. Um módulo separado
significaria tabela `farm_locations` 1-para-1 com `farms`, mais facade, port e adapter — para guardar dois números.
Complexidade acidental, contra [[kiss]].

Contraste: o **SP-3 (rastro de visita) é** um módulo legítimo, porque uma visita georreferenciada tem ciclo de
vida, autor, momento e histórico próprios.

### 3.2 Coordenada é opcional — imposto pela realidade do sistema

Existem **dois** caminhos de criação de fazenda, e nenhum pode exigir coordenada:

| Caminho | Arquivo | Campos |
|---|---|---|
| REST | `farm/api/dto/request/CreateFarmRequest.java` | `name, city, state, producerId` |
| Chat com IA | `ai/infrastructure/tools/dto/FarmCreationRequest.java` | `farmName, city, state, producerName, userId` |

O usuário cria fazenda **conversando com a IA**. Ninguém dita `-13.452134, -56.089201` num chat. Tornar
obrigatório quebraria o `FarmTools` e invalidaria todas as fazendas já cadastradas.

`null` em latitude/longitude tem significado de domínio explícito: **"fazenda ainda não localizada"**.

### 3.3 Tipo `Double`, coluna `double precision` — e por que não `BigDecimal`

O vault tem [[money-and-numeric-precision]] ("dinheiro nunca é `double`"). A regra **não transfere** para
coordenada, e aplicá-la por analogia seria dogmatismo — o próprio [[index]] avisa que toda nota tem um
"quando NÃO aplicar".

A regra do dinheiro existe por dois motivos que não valem aqui:
- **acumulação de erro** — dinheiro é somado, rateado, com juros aplicados em cadeia; coordenada é lida e
  repassada, nunca acumulada;
- **escala legal obrigatória** — dinheiro tem centavos; coordenada não tem escala legal.

`double` oferece ~15–17 dígitos significativos; uma coordenada de precisão centimétrica usa ~9 (`-13.452134`).
Margem de sobra.

**Evidência decisiva no próprio repo** — o consumidor já usa `double` em produção:

- `weather/domain/model/Coordinates.java:9` → `public record Coordinates(double latitude, double longitude)`
- `weather/.../dto/OpenMeteoGeocodingResponse.java:15-16` → `double latitude, double longitude`

Usar `BigDecimal` em `Farm` forçaria conversão `BigDecimal`↔`double` em toda leitura do `weather` — atrito puro,
zero ganho.

**Consequência no schema, declarada explicitamente:** com `Double` (wrapper, pois o campo é opcional e
`double` primitivo não aceita `null`), o Hibernate gera `double precision` (float8) — **não** `numeric(p,s)`.

**Isto não amarra o SP-2.** Se o PostGIS entrar, a coluna vira `geography(Point,4326)` e lat/lon são deriváveis
por `ST_Y`/`ST_X`. Migração natural, não retrabalho.

### 3.4 Endpoint dedicado, não campos espalhados no cadastro

`PATCH /farms/{id}/location`, em vez de adicionar lat/lon a `CreateFarmRequest` e `UpdateFarmRequest`.

Razões:
- os dois fluxos de criação (REST e IA) ficam **intocados** — nada quebra;
- "marcar a fazenda no mapa" é ação de usuário distinta de "editar cadastro";
- `UpdateFarmRequest` continua com a semântica atual (`name`, `city`, `state`), sem virar um saco de campos.

### 3.5 Latitude e longitude andam juntas; não há "remover localização" no SP-1

Uma coordenada pela metade não existe. O endpoint exige **os dois** valores (`@NotNull` em ambos): não é
possível gravar latitude sem longitude. `Farm.hasLocation()` só é `true` quando os dois estão presentes, e
`updateLocation` rejeita chamada com qualquer um deles nulo — defesa em profundidade, já que a Bean Validation
da borda barra antes.

**Apagar a localização de uma fazenda fica fora do SP-1** ([[yagni]]): não há caso de uso conhecido para
"desmarcar o pin". Marcar errado se corrige remarcando. Se a necessidade aparecer, um
`DELETE /farms/{id}/location` é adição trivial e retrocompatível.

### 3.6 A faixa é invariante de domínio, não só anotação de DTO

A validação mora em **dois lugares, com papéis distintos** — e isso não é redundância:

| Onde | Papel |
|---|---|
| `@DecimalMin/@DecimalMax` em `UpdateFarmLocationRequest` | resposta **400 amigável** na borda HTTP — experiência de API |
| guarda em `Farm.updateLocation(...)` | **invariante do domínio** — vale para todo caminho de entrada |

Se a faixa vivesse só na anotação, qualquer caminho que não passe pelo controller — a facade chamada por
outro módulo, o `FarmTools` da IA, um teste — gravaria `latitude = 999` sem reclamação. A anotação protege o
*endpoint*; ela não protege o *invariante*. Vault: [[encapsulation]] ("proteger invariantes") + [[fail-fast]].

Consequência prática nos testes: a faixa é testada em `FarmTest` com JUnit puro — o padrão dominante do repo —
e não exige montar um `@WebMvcTest`. Ver seção 6.

### 3.7 `FarmResponseDetails` fica de fora do SP-1

`FarmResponseDetails` é o DTO que a **IA** enxerga (`ai/.../FarmTools.java:65-70` → `getFarms`). Adicionar
lat/lon ali faria a IA passar a falar de coordenadas — comportamento novo, não pedido, sem caso de uso
definido. Fica fora por [[yagni]].

Registrado aqui porque é uma escolha consciente, não um esquecimento: quando o SP-2 chegar e a IA precisar
responder sobre localização/área, este é o ponto de entrada.

### 3.8 Direção da dependência entre módulos

`Coordinates` já existe em `weather/domain/model/`. **Não** será movido para `shared/` nem `farm` passará a
depender de `weather`.

A dependência hoje é **weather → farm**: `AssessOperationWeatherService` injeta `FarmModuleFacade` e lê
`farm.getCity()`. Inverter criaria ciclo entre módulos.

`weather` lerá `farm.getLatitude()`/`farm.getLongitude()` e montará o próprio `Coordinates` — exatamente o
padrão que o arquivo já usa.

---

## 4. Fluxo

```
━━━━━━━━━━━━━━━ HOJE ━━━━━━━━━━━━━━━

Agrônomo agenda operação no talhão
   |
   v
AssessOperationWeatherService.execute(fieldId, type, date, userId)
   |
   +-- fieldModuleFacade.findFieldById  -> Field
   +-- farmModuleFacade.findFarmById    -> Farm
   |
   v
geocodingPort.findCoordinates(farm.getCity(), farm.getState())   <- HTTP Open-Meteo, TODA vez
   |
   +-- resposta vazia / erro / UF desconhecida --> unavailable("não foi possível localizar %s/%s")
   |                                                  -> agrônomo SEM avaliação
   |
   +-- cidade encontrada -----------------------> Coordinates(centro do MUNICÍPIO)
                                                     -> previsão de até ~100 km do talhão

━━━━━━━━━━━━━━ DEPOIS ━━━━━━━━━━━━━━

Agrônomo abre a fazenda e marca o ponto (pin no mapa ou lat/lon digitados)
   |
   v
PATCH /farms/{id}/location   { latitude, longitude }
   |
   +-- fora de faixa (-90..90 / -180..180)? --SIM--> 400 Bad Request (Bean Validation)
   |
   +-- fazenda existe e é do userId? --NAO--> FarmNotFoundException -> 404
   |
   +-- SIM --> Farm.updateLocation(lat, lon) --> FarmUpdatePort.update --> farms.latitude/longitude
   |
   v
(depois, a qualquer momento)
Agrônomo agenda operação no talhão
   |
   v
AssessOperationWeatherService.execute(...)
   |
   +-- farm.hasLocation()? --SIM--> new Coordinates(farm.getLatitude(), farm.getLongitude())
   |                                   -> ZERO HTTP de geocoding
   |                                   -> previsão do ponto REAL da fazenda
   |
   +-------------------- NAO--> geocodingPort.findCoordinates(city, state)
                                   -> comportamento de hoje, INTACTO
                                   |
                                   +-- vazio --> unavailable(...)  (como hoje)
   |
   v
weatherForecastPort.findDailyForecast(coordinates, date) -> riskAnalyzer.analyze(type, forecast)
```

O fallback é **adição, não substituição**: nenhuma fazenda já cadastrada muda de comportamento até que alguém
marque sua localização.

---

## 5. Mudanças por arquivo

### Módulo `farm`

| Arquivo | Mudança |
|---|---|
| `domain/entity/Farm.java` | campos `Double latitude, longitude`; método `updateLocation(Double, Double)`; método `hasLocation()` |
| `infrastructure/repository/entity/FarmJpaEntity.java` | `@Column(name="latitude")` / `@Column(name="longitude")`, `Double`, nullable |
| `infrastructure/repository/mapper/FarmPersistenceMapper.java` | **nenhuma mudança** — MapStruct mapeia por nome automaticamente quando `Farm.latitude` e `FarmJpaEntity.latitude` coincidem |
| `domain/dto/request/` | novo `UpdateFarmLocationDomainRequest(Long id, Double latitude, Double longitude, String userId)` |
| `application/service/` | novo `UpdateFarmLocationService` — segue o padrão de `UpdateFarmService` (find → valida dono → muta → persiste) |
| `application/facade/FarmModuleFacade{,Impl}.java` | novo método `updateFarmLocation(UpdateFarmLocationDomainRequest)` |
| `api/dto/request/` | novo `UpdateFarmLocationRequest(Double latitude, Double longitude)` com `@NotNull` + `@DecimalMin/@DecimalMax` |
| `api/controller/FarmController.java` | novo `updateFarmLocation` → `PATCH /farms/{id}/location` |
| `api/dto/response/FarmResponse.java` | expor `latitude`/`longitude` |
| `api/mapper/FarmApiMapper.java` | **nenhuma mudança** — mesmo motivo (mapeamento por nome) |
| `test/.../fixture/FarmFixture.java` | **obrigatório** — `FarmFixture.java:118` faz `new FarmResponse(...)` posicional com 8 argumentos; adicionar 2 componentes ao record **quebra a compilação** até a chamada ser atualizada |
| `domain/enums/FarmErrorCode.java` | `FARM_LOCATION_UPDATE_FAILED("farm.location.update.failed")` |
| `resources/messages.properties` | **duas** chaves, seguindo o padrão de `messages.properties:233-246`: `farm.location.update.failed` e `farm.location.update.failed.detail` |

### Módulo `weather`

| Arquivo | Mudança |
|---|---|
| `application/service/AssessOperationWeatherService.java` | extrair `resolveCoordinates(Farm)`: usa `farm.hasLocation()` primeiro, cai no `geocodingPort` só se ausente |

Nenhuma mudança em `GeocodingPort`, `OpenMeteoGeocodingAdapter`, `Coordinates` ou `WeatherForecastPort`.

### Schema

`ddl-auto=update` (`application.properties:8`) adiciona as duas colunas nullable automaticamente no próximo boot.
**Nenhuma ação manual, nenhuma extensão, nenhuma troca de imagem** — a coluna `double precision` é tipo nativo do
`postgres:16.11-alpine` que já roda (`docker-compose.yml:77`).

---

## 6. Testes

Padrão do repo (66 arquivos de teste; `FarmFixture` já existe). Nomes no formato `methodUnderTest_state_result`,
substantivo de domínio em inglês, verbo/resultado em pt-BR.

**`UpdateFarmLocationServiceTest`**
- `updateLocation_validCoordinates_gravaLatitudeLongitude`
- `updateLocation_inactiveFarm_lancaFarmNotFound`
- `updateLocation_otherOwnerFarm_lancaFarmNotFound` — o commit `8a62a2f` ("impede que talhão de outro dono entre no relatório") mostra que isolamento por dono já mordeu neste repo
- `updateLocation_nullCoordinates_lancaBusinessException`

**`FarmControllerTest`** (estender o existente — `@ExtendWith(MockitoExtension.class)` + `@InjectMocks`)
- `updateFarmLocation_validRequest_retorna200`

> ⚠️ **Não** colocar aqui os testes de faixa fora do intervalo. `FarmControllerTest:29-41` é Mockito puro, sem
> contexto Spring: o controller é instanciado pelo Mockito e o método é chamado direto, então a Bean Validation
> **nunca executa**. Um teste esperando 400 ali receberia 200 — falso positivo que dá sensação de cobertura sem
> cobrir nada. A faixa é testada no domínio (abaixo), onde o invariante realmente mora.
>
> O único padrão de controller com contexto real no repo é `OperationControllerTest:34-38` (`@WebMvcTest` +
> `@Import({SecurityConfig, JwtAuthConverter})` + `@TestPropertySource` do `jwk-set-uri` + `@MockitoBean` para
> facade, mapper e os 4 exception handlers). Setup pesado — não se justifica para provar que um número está
> entre -90 e 90.

**`FarmTest`** (entidade, estender o existente — JUnit puro, padrão dominante do repo)
- `hasLocation_bothCoordinatesPresent_retornaTrue`
- `hasLocation_nullLatitude_retornaFalse`
- `updateLocation_latitudeOutOfRange_lancaBusinessException` ← a faixa mora aqui
- `updateLocation_longitudeOutOfRange_lancaBusinessException`

**`AssessOperationWeatherServiceTest`** — **arquivo novo**, o módulo `weather` não tem nenhum teste hoje
(`find src/test -ipath '*weather*'` retorna vazio). Exige mockar 5 colaboradores: `FieldModuleFacade`,
`FarmModuleFacade`, `GeocodingPort`, `WeatherForecastPort` e `OperationWeatherRiskAnalyzer`. É o item de maior
esforço do SP-1 — e o mais valioso.
- `assessWeather_farmWithCoordinates_naoChamaGeocoding` ← **este é o teste-tese do SP-1**
  (`verify(geocodingPort, never()).findCoordinates(any(), any())`)
- `assessWeather_farmWithoutCoordinates_usaGeocodingComoFallback`

---

## 7. Performance

Verificado, conforme exigido:

- **N+1:** não há risco. As duas colunas são escalares na própria tabela `farms`, carregadas no mesmo SELECT da
  entidade. Nenhuma associação nova, nenhum `@OneToMany`, nenhum lazy loading adicional.
- **Ganho medível:** para fazenda com coordenada, elimina **uma chamada HTTP externa por avaliação de clima**.
  É o principal ganho de performance do SP-1 e é observável (o log
  `context=geocoding, action=resolve` deixa de aparecer).
- **Cache:** desnecessário. O dado passa a vir da própria linha já carregada; não há o que cachear.

---

## 8. Segurança

- **IDOR / BOLA:** `UpdateFarmLocationService` resolve a fazenda por `findPort.findById(id, userId)` — o mesmo
  par (id, userId) que `UpdateFarmService` já usa. Fazenda de outro dono resulta em `FarmNotFoundException`
  (404), sem vazar existência. Coberto por `updateLocation_otherOwnerFarm_lancaFarmNotFound`.
- **Entrada hostil:** faixa validada na borda por Bean Validation (fail-fast), antes de chegar ao domínio.
- **PII:** coordenada de propriedade rural é dado sensível de negócio. Os logs registram `farmId`, nunca o par
  lat/lon — coerente com o padrão de log já adotado no projeto.

---

## 9. Riscos

| Risco | Probabilidade | Mitigação |
|---|---|---|
| `FarmResponse` ganha campos e quebra consumidor do frontend | Baixa | Adição de campo em JSON é retrocompatível; o frontend ignora o que não conhece |
| Testes existentes de `farm` quebram ao mudar a entidade | Média | `FarmFixture` centraliza a construção; os 12 arquivos de teste do módulo rodam antes do merge |
| Coordenada trocada (lat no lugar de lon) passar despercebida | Média | Faixas diferentes (±90 vs ±180) pegam parte dos casos; o pin no mapa do frontend elimina o resto |

**Risco herdado, registrado aqui para o SP-2 (não afeta o SP-1):** `docker-compose.yml:88` usa volume nomeado
`postgres_data`, já populado. A imagem `postgis/postgis` cria a extensão na fase `initdb`, que **só roda com
diretório de dados vazio**. Trocar a imagem sobre o volume existente faz o container subir sem a extensão, e o
Hibernate falha com `type "geography" does not exist` — **aplicação fora do ar**. Correção: rodar
`CREATE EXTENSION IF NOT EXISTS postgis;` uma vez no banco existente. Descobrir isso na véspera da defesa
seria catastrófico.

---

## 10. Contexto do TCC

Avaliação honesta: **o SP-1 sozinho não sustenta uma defesa** — são dois campos e um fallback. Ele é a fundação
obrigatória, e seu valor de banca está em ser um conserto justificado por evidência (previsão do lugar errado),
não uma feature adicionada.

O que sustenta a defesa é o **SP-2**: banco espacial e, sobretudo, a **área do talhão deixando de ser digitada
para ser derivada da geometria** (`ST_Area`) — hoje `FieldJpaEntity.area` é um `BigDecimal` que ninguém confere.
Isso é argumento de *integridade de dado*, com literatura e profundidade para defender.

Se o prazo apertar, corte o SP-3, nunca o SP-2.

---

## 11. Viabilidade — verificada por observação

Baseline do repositório antes de qualquer mudança (`./mvnw -B test`, exit code 0):

```
Tests run: 179, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Cinco verificações feitas por observação, cada uma eliminando uma classe de erro:

| Verificação | Comando/arquivo | Resultado |
|---|---|---|
| Queries com projeção por construtor quebrariam ao mudar a entidade | `grep "@Query"` em `farm/` | **Nenhuma.** As 6 queries são `SELECT f FROM FarmJpaEntity f` — entidade inteira |
| Uso posicional de `new Farm(...)` quebraria com `@AllArgsConstructor` | `grep "new Farm("` em `src/main` + `src/test` | **Nenhum.** Todo mundo usa `@Builder` |
| MapStruct falharia o build com propriedade não mapeada | doc oficial + `pom.xml` | `unmappedTargetPolicy` default é **WARN**, e o `pom.xml` não sobrescreve. Além disso, campos de mesmo nome são mapeados sem `@Mapping` |
| `ddl-auto=update` travaria a tabela ao adicionar coluna | pesquisa + `application.properties:8` | Coluna **nullable** não faz table rewrite nem toma `ACCESS EXCLUSIVE`. (Seria problema com `NOT NULL` — não é o caso) |
| Algum record quebraria em compile time | `grep "new FarmResponse("` | **Exatamente um:** `FarmFixture.java:118`. Já listado na seção 5 |

**Limite declarado:** o build **com** as mudanças aplicadas não foi executado — elas ainda não existem. "Compila"
é inferência fundamentada nas cinco verificações acima, não fato observado. O primeiro passo da implementação
deve ser rodar `./mvnw -B test` e comparar com o baseline de 179.

**Esforço, do mais barato ao mais caro:**

1. `Farm` + `FarmJpaEntity` + `FarmFixture` — mecânico, mappers não mudam
2. `UpdateFarmLocationService` + facade + DTOs — cópia estrutural de `UpdateFarmService`
3. Endpoint + `FarmResponse` + mensagens — mecânico
4. `AssessOperationWeatherServiceTest` — **arquivo novo, 5 mocks**; o item que realmente custa

---

## Fontes consultadas

- [PostGIS — When to use the Geography data type](https://postgis.net/docs/using_postgis_dbmanagement.html) · [ST_Area (geography)](https://postgis.net/docs/ST_Area.html) — via context7
- [Hibernate ORM — Spatial](https://github.com/hibernate/hibernate-orm/blob/main/documentation/src/main/asciidoc/userguide/chapters/query/spatial/Spatial.adoc) — via context7; DDL gerado para JTS é `geometry` sem SRID
- [postgis/docker-postgis](https://github.com/postgis/docker-postgis) — extensões criadas na fase `initdb`
- [Leaf — field boundaries across providers](https://withleaf.io/en/tutorials/how-leaf-s-api-manages-field-boundaries-across-providers/) — GeoJSON como formato de transporte (relevante ao SP-2)
