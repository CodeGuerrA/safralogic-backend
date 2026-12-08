# SafraLogic Backend

![Java 21](https://img.shields.io/badge/Java-21-007396)
![Spring Boot 4.2.0](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F)
![Spring AI 2.1.0](https://img.shields.io/badge/Spring_AI-2.1.0-6DB33F)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-4169E1)

API REST do **SafraLogic, Plataforma de Gestão Agropecuária Inteligente**. O projeto é o Trabalho
de Conclusão de Curso em Engenharia de Software da Faculdade SENAI Fatesg, de Carlos Garcia,
Guilherme Rubatto e Yuri Dourado.

O sistema atende o agrônomo e o consultor técnico na rotina da propriedade rural:

- cadastro de produtores, fazendas e talhões;
- ciclos de cultivo, operações e visitas a campo;
- leitura automática de laudos de análise de solo;
- calculadora agronômica que devolve a fórmula e a fonte de cada resultado;
- relatórios em PDF e risco climático das operações;
- sincronização para o aplicativo funcionar sem sinal;
- assistente por chat que executa parte dessas tarefas em linguagem natural, apoiado nas bases
  públicas da Embrapa.

O frontend web vive em outro repositório (`safralogic-frontend`). Este documento descreve o estado
do código nesta branch; onde algo ainda não é o ideal, a seção [Limitações conhecidas](#limitações-conhecidas)
diz.

## Sumário

- [Como executar](#como-executar)
- [Banco de dados](#banco-de-dados)
- [Testes](#testes)
- [Arquitetura](#arquitetura)
- [Módulos e rotas](#módulos-e-rotas)
- [Relatórios assíncronos](#relatórios-assíncronos)
- [Sincronização para o aplicativo offline](#sincronização-para-o-aplicativo-offline)
- [Assistente de IA](#assistente-de-ia)
- [Análise de solo e calculadora](#análise-de-solo-e-calculadora)
- [Clima](#clima)
- [Segurança](#segurança)
- [Stack](#stack)
- [Aderência ao TCC](#aderência-ao-tcc)
- [Limitações conhecidas](#limitações-conhecidas)
- [Padrões de desenvolvimento](#padrões-de-desenvolvimento)

---

## Como executar

### Pré-requisitos

- Docker e Docker Compose.
- Java 21 e Maven, só para rodar fora do Docker (o repositório traz o `./mvnw`).
- Chave da API Anthropic e credenciais da AgroAPI Embrapa. A aplicação não sobe sem
  `ANTHROPIC_API_KEY`.

### Passo a passo

1. Clone o repositório.

   ```bash
   git clone git@github.com:CodeGuerrA/safralogic-backend.git
   ```

2. Configure as variáveis de ambiente.

   ```bash
   cp .env.example .env
   ```

   Preencha as variáveis marcadas `[OBRIGATÓRIA]` no `.env.example`: senhas do PostgreSQL, do
   MySQL e do admin do Keycloak, `KEYCLOAK_CLIENT_SECRET`, `ANTHROPIC_API_KEY`, as credenciais da
   AgroAPI, as de SMTP e `DOCUMENT_PEPPER`. O arquivo tem 10 seções (0 a 9): portas, PostgreSQL,
   Keycloak, SMTP, Anthropic, AgroAPI, Redis, SeaweedFS, LGPD e CORS.

3. Suba a stack completa.

   ```bash
   docker compose up -d
   ```

   | Serviço | Porta no host | Observação |
   |---|---|---|
   | `backend` | 8092 (container 8082) | API; Swagger em `http://localhost:8092/swagger-ui.html` com `SWAGGER_ENABLED=true` |
   | `postgres` | 5440 | banco principal |
   | `keycloak` | 8081 | console admin |
   | `keycloak-db` (MySQL) | 3310 | banco do Keycloak |
   | `redis` | 6382 | códigos de recuperação de senha |
   | `seaweedfs` | 9010 | API S3 |
   | `seaweedfs-admin` | 9011 | painel |
   | `seaweedfs-init` | n/a | cria o bucket e termina |

   As portas do host mudam pela seção 0 do `.env.example` e ficam publicadas só em `127.0.0.1`.
   Para o emulador Android alcançar a API, rode `adb reverse tcp:8092 tcp:8092`. As origens de CORS
   dentro do Docker vêm de `CORS_ALLOWED_ORIGINS` no `.env` (o `docker-compose.yml` repassa a
   variável, com `localhost` como padrão).

4. Configure o Keycloak. O realm `safralogic-realm` (client `safralogic-client`, papéis
   `AGRONOMO` e `DEV`) é importado de `keycloak/realm-export.json` no primeiro boot
   (`start-dev --import-realm`). No console em `http://localhost:8081`, abra `safralogic-realm`,
   depois Clients, `safralogic-client` e Credentials. Copie o Client Secret para
   `KEYCLOAK_CLIENT_SECRET` no `.env` e reinicie o backend. A porta 8081 é o padrão de
   `KEYCLOAK_PORT`.

   O realm já nasce com a política de senha, o bloqueio por tentativas e o papel `manage-users` da
   conta de serviço. Para um realm importado antes disso, rode (repetível):

   ```bash
   sh docs/keycloak/harden-existing-realm.sh
   ```

5. Crie o primeiro usuário. `POST /api/v1/users` exige o papel `DEV`, e o realm importado só traz a
   conta de serviço do client: nenhum usuário humano, e o código não cria usuário na subida. Crie a
   primeira conta `DEV` no console do Keycloak (Users, Add user, senha em Credentials, papel em Role
   mapping). Com um usuário `DEV`, as demais contas saem pela API:

   ```bash
   curl -X POST http://localhost:8092/api/v1/users \
     -H "Authorization: Bearer <token de um usuário DEV>" \
     -H "Content-Type: application/json" \
     -d '{"firstName":"Joao","lastName":"Silva","email":"joao@exemplo.com"}'
   ```

   A senha temporária vai por e-mail (SMTP configurado). O primeiro acesso a define em
   `PUT /api/v1/users/{id}/set-password`.

6. Opcional: rode o backend fora do Docker.

   ```bash
   docker compose up -d postgres keycloak keycloak-db redis seaweedfs seaweedfs-init
   ./mvnw spring-boot:run
   ```

   Nesse modo a API sobe em 8082, e as variáveis do `.env` precisam estar exportadas no shell.

---

## Banco de dados

O schema muda só por **migração versionada do Flyway**, em
[`src/main/resources/db/migration`](src/main/resources/db/migration). O Hibernate só confere as
entidades (`spring.jpa.hibernate.ddl-auto=validate`): entidade que mudou sem migração impede a
subida.

| Migração | O que faz |
|---|---|
| `V1__baseline.sql` | Schema de 25/11/2026. Banco com dados e sem histórico do Flyway recebe a linha de base na versão 1 (`spring.flyway.baseline-on-migrate`), sem rodar a V1; banco vazio é criado por ela. |
| `V2__scripts_manuais_pendentes.sql` | Aplica, de forma idempotente, o que os scripts de [`docs/sql/`](docs/sql/) faziam: unicidades parciais, índice do feed dos relatórios e retirada dos CHECK antigos de enum. |
| `V3__sem_chaves_estrangeiras_entre_modulos.sql` | Derruba as chaves estrangeiras que ligavam um módulo a outro. |
| `V4__indice_agrilibrary_no_item_diagnostico.sql` | Cria, sem travar a tabela, o índice da coluna que perdeu a chave. `spring.flyway.postgresql.transactional-lock=false` deixa a V4 rodar fora de transação. |
| `V5__tabelas_no_schema_do_modulo.sql` | Move cada tabela para o schema do seu módulo (Fase 3a). |
| `afterMigrate.sql` | Callback que tira o acesso do `safralogic_app` ao histórico do Flyway depois de cada migração. |

Mudança nova de banco é um arquivo `V6__...` em diante, com o schema escrito (`farm.farms`, não
`farms`): o Flyway tem conexão própria, sem o caminho dos schemas da aplicação. Migração aplicada não
se edita. Deploy e reversão de V3 a V5: [`db/rollback/README.md`](db/rollback/README.md).

### Usuários separados

O bootstrap em [`db/bootstrap`](db/bootstrap) cria dois usuários:

| Usuário | Papel |
|---|---|
| `safralogic_migrator` | Dono da estrutura; usado só pelo Flyway. |
| `safralogic_app` | Só lê e grava dados, com `search_path` fixo e tempos-limite. |

Rode uma vez, com o superusuário, e preencha as variáveis do `.env` (veja `.env.example`). Os valores
abaixo são marcadores:

```bash
DB_MIGRATOR_PASSWORD=<senha do migrator> DB_APP_PASSWORD=<senha do app> POSTGRES_PASSWORD=<senha do superusuário> ./db/bootstrap/bootstrap.sh
```

Sem `FLYWAY_USER` e `DB_APP_USER`, o backend continua conectando como `POSTGRES_USER`.

### Um schema por módulo

O bootstrap cria os 15 schemas (`agrilibrary`, `agrocalculator`, `alert`, `cycle`, `farm`, `field`,
`inventory`, `operation`, `producer`, `reports`, `soilanalysis`, `sync`, `account`, `visit` e
`zarc`) com o `safralogic_migrator` como dono. O módulo `user` usa o schema `account`, porque `user`
é palavra reservada no PostgreSQL.

O SQL nativo e os `@Formula` não levam schema: cada conexão do pool recebe o `SET search_path` de
`spring.datasource.hikari.connection-init-sql`, qualquer que seja o usuário, e a role
`safralogic_app` tem o mesmo caminho. Módulo novo com tabela entra nos dois lugares e no bootstrap.
Os scripts de [`docs/sql/`](docs/sql/) ficam como histórico.

### Isolamento entre módulos (Fase 2)

Um módulo não tem associação JPA nem chave estrangeira para a tabela de outro: guarda só o id
(`producerId`, `farmId`, `fieldId`, `agriLibraryId`), e a aplicação confere a referência pelas portas
do módulo dono, nunca pelo repositório JPA dele. Cada consumidor recebe a porta estreita do papel que
usa (`FarmOwnershipReader`, `OwnedFieldIdsReader`, `FieldContextReader`, `AgriLibraryByIdsReader`,
entre outras), e cada porta devolve um registro do contrato (`FarmContext`, `FieldContext`,
`ProducerRef`, `AgriLibraryRef`), não a entidade do dono. O que as chaves garantiam passou a ser
conferido na criação (`CreateFarmService`, `CreateFieldService` e as guardas de operação, safra e
visita). O `CrossModuleIntegrityWithoutForeignKeysTest` prova isso contra o PostgreSQL: o banco aceita
a linha órfã, a aplicação recusa antes de gravar.

- **Só o feed de sincronização lê tabela de outro módulo por SQL.** O `SyncFeedSource` junta `farms`,
  `fields` e `soil_analyses` de propósito, como modelo de leitura do app. O
  `NativeSqlModuleBoundariesTest` lê todo SQL escrito à mão, `@Formula` e JPQL de `src/main` e reprova o
  que citar tabela ou entidade de outro módulo; o feed é a única exceção, com o nome escrito no teste.
  O feed fica em SQL porque pagina por data de alteração na junção; trocar pela porta traria o
  conjunto inteiro do usuário para a memória a cada página.
- **As contagens passam pela porta do módulo dono.** Talhões por fazenda e fazendas por produtor, que
  eram `@Formula` lendo a tabela do outro módulo, vêm de `FieldCountsByFarmReader` e
  `FarmCountsByProducerReader`, uma consulta por página. A contagem só é calculada quando vai para a
  resposta (o GET de uma fazenda ou produtor usa `findByIdWithFieldCount` e `findByIdWithFarmCount`).
  Os ids vão em lotes de 1.000 (`IdBatches`, abaixo do limite de parâmetros do driver), e a falha da
  porta vira o erro de leitura do próprio módulo (`FARM_READ_FAILED`, `PRODUCER_READ_FAILED`).
- **O dono do talhão tem duas escritas da mesma regra:** em Java (`FieldOwnershipAdapter`) e em SQL
  (`SyncFeedSource`). O `FieldOwnershipRuleMatchesFeedTest` roda as duas no PostgreSQL e falha se
  divergirem.
- **Mais consultas por requisição.** Sem a junção, o dono do talhão vem de consultas separadas às
  portas dos outros módulos. O `FieldOwnershipQueryCountTest` mede o custo, que não cresce com a
  quantidade de talhões.
- **Nome de migração em português.** `V3__sem_chaves_estrangeiras_entre_modulos` e
  `V4__indice_agrilibrary_no_item_diagnostico` seguem o padrão do repositório (a
  `V2__scripts_manuais_pendentes` já era assim): a descrição é texto para quem lê o histórico do
  Flyway, não identificador de código. É exceção consciente ao inglês técnico.

---

## Testes

```bash
./mvnw test
```

Os testes ficam em `src/test` (628 arquivos `*Test.java`):

- unitários de domínio e serviços com mocks;
- testes de arquitetura (pacote `architecture`) que leem os imports e as chamadas de log de
  `src/main`;
- controllers com `MockMvc`;
- adapters com `@DataJpaTest` sobre H2 em memória (`src/test/resources/application.properties`).

Os testes que precisam de PostgreSQL real só rodam com `SYNC_PG_URL` definido; sem ele, são
ignorados. Os grupos `llm` e `external` ficam fora da execução padrão
(`surefire.excludedGroups=llm,external` no `pom.xml`). Para rodar os testes que chamam o modelo de
verdade:

```bash
./mvnw test -Dgroups=llm -Dsurefire.excludedGroups=
```

---

## Arquitetura

**Monólito modular com Arquitetura Hexagonal (Ports & Adapters).** Cada módulo é um contexto
delimitado com quatro camadas:

```
modules/<modulo>/
├── api/             controller, dto (request/response), mapper   borda HTTP
├── application/     facade, service, listener, event, exception  casos de uso
├── domain/          entity, enums, port, service, dto            regras de negócio
└── infrastructure/  repository/{entity,adapter,mapper}, external JPA, S3, Keycloak, APIs
```

Alguns módulos têm pastas a mais (`sync/domain/model`, `weather/infrastructure/config`,
`soilanalysis/infrastructure/pdf`), mas a divisão em quatro camadas é a mesma.

| Decisão | Como está no código |
|---|---|
| Domínio sem JPA e sem framework | Entidades e serviços de domínio são classes Java simples. As entidades JPA ficam em `infrastructure/repository/entity`, e os mappers convertem. Os serviços de domínio não levam anotação do Spring: cada módulo os registra numa `*DomainConfig` da própria infraestrutura. O `DomainFrameworkIndependenceTest` lê os imports de `modules/*/domain` e falha se aparecer Spring, Jakarta, JPA, AWS, Jackson ou Hibernate. O Lombok, que só gera código na compilação, continua no domínio. |
| Domínio sem depender das camadas de fora | Nenhum arquivo de `modules/*/domain` importa `application`, `api` ou `infrastructure` (`DomainOuterLayerIndependenceTest`). Quando a entidade ou a calculadora recusa um dado, lança uma `DomainRuleException` (`shared/exception`), que não conhece HTTP: o tratador global responde 400 com a mensagem da chave, e o chat repassa a mensagem. Erro que pede outro status é `BusinessException`, lançada da aplicação para fora. |
| Paginação | As portas de listagem recebem `PageQuery` e devolvem `PageResult` (`shared/pagination`). `Page` e `Pageable` do Spring Data ficam da aplicação para fora. |
| Valores numéricos | `BigDecimal` criado a partir de `String`, com escala e `RoundingMode` explícitos nas divisões dos serviços de cálculo. |
| Ports & Adapters | O domínio declara as portas (`*Port`); a infraestrutura implementa (`*PersistenceAdapter`, `*QueryAdapter`, `S3StorageAdapter`, `OpenMeteoForecastAdapter`, `SpringAiSoilReportExtractionAdapter`, `KeycloakIdentityProviderAdapter`, `RedisPasswordRecoveryCodeAdapter`). |
| Comunicação entre módulos | Por facades (`*ModuleFacade`), portas públicas e eventos Spring. Testes que leem os imports de `src/main` conferem as fronteiras (`CadastroModuleBoundariesTest`, `PlatformModuleBoundariesTest`): dependência nova entre módulos falha no teste. A dívida que ainda existe fica listada, em conjunto fechado, dentro do próprio teste. |
| Exclusão lógica | Flag `active` com `@SQLRestriction("active = true")` em 8 entidades JPA: `agrilibrary`, `farm`, `field`, `inventory` (itens), `operation`, `producer`, `user` e `visit`. |
| Mapeamento | MapStruct, com 29 mappers gerados em compilação. |
| `shared/` | Segurança (`SecurityConfig`, `JwtAuthConverter`, `RateLimitingFilter`), handlers globais de exceção, utilitários e o suporte à sincronização (`shared/sync`: criação idempotente, `ETag` e `If-Match`). |

### Eventos entre módulos

| Evento | Publicado por | Efeito |
|---|---|---|
| `ProducerDeletedEvent` | `producer` | `farm` desativa as fazendas do produtor |
| `FarmDeletedEvent` | `farm` | `field` desativa os talhões da fazenda |
| `FieldDeletedEvent` | `field` | `operation` desativa as operações do talhão; `cycle` encerra a safra em andamento |
| `UserDeletedEvent` | `user` | `producer` e `agrilibrary` desativam os registros do usuário |
| `SoilAnalysisUploadedEvent` | `soilanalysis` | extração assíncrona do laudo (pool próprio) |
| `SoilAnalysisExtractedEvent` | `soilanalysis` | `agrocalculator` gera o diagnóstico automático do laudo |
| `ReportRequestedEvent` | `reports` | geração assíncrona do PDF (pool próprio) |

**Exclusão em cascata em uma transação só.** Excluir talhão, fazenda ou produtor
(`DeleteFieldService`, `DeleteFarmService`, `DeleteProducerService`) roda em um único
`@Transactional`. Os ouvintes de `FarmDeletedEvent`, `FieldDeletedEvent` e `ProducerDeletedEvent`
usam `@EventListener` simples (síncrono, na mesma thread e na mesma transação): se qualquer etapa da
cascata falhar, a exclusão inteira volta. Ao excluir um talhão, a safra em andamento é encerrada
(`CloseActiveCycleByFieldIdService`, sem cobrar visitas abertas nem operações pendentes) e as
operações dele são desativadas. Visitas e laudos não mudam.

---

## Módulos e rotas

Todas as rotas ficam sob `/api/v1`. A documentação interativa fica em `/swagger-ui.html`, só com
`SWAGGER_ENABLED=true`.

| Módulo | Responsabilidade | Rotas principais |
|---|---|---|
| `user` | Usuários, login, renovação de token, logout, recuperação de senha por código com TTL (Redis), troca de e-mail, papéis, limpeza remota do aparelho | `/auth/*`, `/users/*`, `POST /users/{id}/remote-wipe` |
| `producer` | Produtores rurais; CPF/CNPJ gravado como hash HMAC-SHA256 | `/producers`, `/producers/search` |
| `farm` | Fazendas do produtor, com latitude e longitude | `/farms`, `PATCH /farms/{id}/location` |
| `field` | Talhões da fazenda (área, cultura, tipo de solo), com restauração | `/fields`, `POST /fields/{id}/restore` |
| `cycle` | Ciclos de cultivo por talhão (`ACTIVE` e `COMPLETED`) | `/fields/{id}/cycles`, `PUT /cycles/{id}/finalize` |
| `operation` | Operações (`PLANTING`, `SPRAYING`, `FERTILIZING`, `HARVESTING`, `LIMING`, `OTHER`), status `PENDING` e `COMPLETED`; reagendamento recusado para operação concluída; reabertura de concluída | `/operations`, `PATCH /operations/{id}/reschedule`, `PUT /operations/{id}/finalize`, `PUT /operations/{id}/reopen` |
| `visit` | Visitas técnicas com diagnóstico, itens por severidade (`SeverityLevel`) e fotos | `/fields/{id}/visits`, `/visits/{id}/photos`, `/visits/photos/{objectKey}` |
| `soilanalysis` | Upload do laudo em PDF, extração automática em camadas, revisão manual de camada | `/fields/{id}/soil-analyses`, `/soil-analyses/{id}/layers`, `POST /soil-analyses/{id}/extract` |
| `agrocalculator` | Calculadora agronômica, histórico de cálculos por talhão, diagnóstico, interpretação e adubação por camada do laudo | `/agro-calculations/*`, `/fields/{id}/agro-calculations/*`, `/soil-analyses/{id}/diagnosis` |
| `zarc` | Janela de plantio do ZARC por talhão, avaliação de uma data, perfil ZARC do talhão e plano de plantio da safra | `GET /fields/{fieldId}/planting-window`, `GET /fields/{fieldId}/planting-window/evaluation`, `PUT /fields/{fieldId}/zarc-profile`, `PUT /cycles/{cycleId}/planting-plan` |
| `inventory` | Itens de estoque com entradas, ajustes e movimentos; insumos de cada operação | `/inventory-items`, `/inventory-items/{id}/entries`, `/inventory-items/{id}/adjustments`, `/inventory-items/{id}/movements`, `/operations/{operationId}/inputs` |
| `alert` | Alertas do usuário: listagem, contagem de não lidos e marcação como lido | `/alerts`, `/alerts/unread-count`, `PUT /alerts/{id}/read`, `PUT /alerts/read-all` |
| `ndvi` | Série de NDVI por talhão, com imagens Sentinel-2 L2A do Planetary Computer (`NDVI_ENABLED`) | `GET /ndvi/fields/{fieldId}/series` |
| `reports` | Relatórios em PDF (`VISIT`, `MANAGEMENT`, `FULL_SEASON`), geração assíncrona, exportação de cálculos de solo | `POST /reports/generate`, `/reports/{id}`, `/reports/{id}/pdf` |
| `agrilibrary` | Biblioteca de pragas, doenças e deficiências (`PEST`, `DISEASE`, `DEFICIENCY`) por usuário | `/agricultural-libraries` |
| `weather` | Risco climático de uma operação e previsão de 16 dias da fazenda | `/weather/operation-risk`, `/weather/farms/{id}/forecast` |
| `ai` | Assistente por chat com streaming SSE, *tool calling* e ações com confirmação | `POST /ai/stream`, `POST /ai/actions/{id}/confirm`, `/cancel` e `/undo`, `POST /ai/suspended-task/resume`, `DELETE /ai/suspended-task` |
| `sync` | Feed de mudanças por entidade para o aplicativo offline | `GET /sync/changes/{entity}` |
| `storage` | Object storage S3 (SeaweedFS, pelo SDK do MinIO) para fotos, laudos e relatórios; sem controller, só portas usadas por `visit`, `soilanalysis` e `reports` | n/a |

---

## Relatórios assíncronos

`POST /reports/generate` não monta o PDF na requisição. Ele grava o pedido com status `GENERATING` e
responde **202 Accepted**, com o cabeçalho `Location` apontando para `GET /api/v1/reports/{id}`.

| Item | Valor |
|---|---|
| Pool de geração | `reportTaskExecutor`: 4 threads, fila de 50 |
| Estados finais | `READY` ou `FAILED`, com um `ReportFailureCode` (`GENERATION_ERROR`, `STORAGE_UNAVAILABLE`, `SYSTEM_BUSY`, `INTERRUPTED`) |
| Relatórios em geração por pessoa | No máximo 3 ao mesmo tempo (`MAX_GENERATING_PER_OWNER`); acima disso, o pedido é recusado |
| Recuperação na subida | Relatório preso em `GENERATING` há mais de 10 minutos vira `FAILED` com `INTERRUPTED` (`InterruptedReportsRecovery`) |

---

## Sincronização para o aplicativo offline

O módulo `sync` expõe `GET /api/v1/sync/changes/{entity}` com cursor e paginação (`limit` padrão 200,
máximo 500).

| Item | Valor |
|---|---|
| Entidades | `library`, `producers`, `farms`, `fields`, `cycles`, `operations`, `visits`, `soil-analyses`, `soil-analysis-layers`, `soil-calculations` e `reports` |
| Exclusões | Chegam como lápides (`sync_tombstones`), guardadas por 180 dias; cursor mais velho recebe 410, e o aplicativo refaz a carga daquela entidade |
| Limpeza das lápides | Rotina diária às 3h30, horário de Brasília (`SyncTombstonePurgeJob`), em lotes de 5.000 |
| Carregadores | Cada módulo entrega o próprio (`*SyncConfig`); um teste confere que toda entidade do feed tem exatamente um |
| Escrita | `shared/sync` oferece criação idempotente por `clientRequestId` (`IdempotentCreation`) e `ETag` com `If-Match` opcional em PUT e PATCH |
| Limpeza remota | `POST /users/{id}/remote-wipe` só pode ser pedida pelo dono da conta e faz o `/auth/refresh-token` recusar o token anterior |

---

## Assistente de IA

Sistema multiagente construído com **Spring AI 2.1.0 e Anthropic Claude**. A resposta é transmitida
por **Server-Sent Events** (`Flux<String>`, WebFlux). Além do texto, o fluxo envia os eventos
`{"event":"thinking"}` e `{"event":"done"}` e, a cada ferramenta chamada, `tool_start` seguido de
`tool_done` ou `tool_error` (`ToolCalls`, a fonte única desse protocolo).

```mermaid
flowchart TD
    A["POST /api/v1/ai/stream<br/>mensagem e arquivo opcional"] --> B{"Tem arquivo?"}
    B -- sim --> C["OcrWorker<br/>lê o laudo (PDF ou imagem)"]
    C --> N["SoilAnalysisResultFormatter<br/>formata a tabela"]
    N --> AV["Aviso fixo:<br/>leitura para consulta"]
    B -- não --> D["RouterWorker<br/>claude-haiku-4-5"]
    D --> E{"RouteDecision"}
    E -- PRODUCER --> F["ProducerWorker"]
    E -- FARM --> G["FarmWorker"]
    E -- FIELD --> H["FieldWorker"]
    E -- OPERATION --> I["OperationWorker"]
    E -- SOIL_ANALYSIS --> J["SoilAnalysisWorker"]
    E -- VISIT --> V["VisitWorker"]
    E -- SEASON_RESULT --> S["SeasonWorker"]
    E -- SOIL_CALCULATION --> SC["SoilCalculationWorker"]
    E -- SIMPLE_AGRO --> K["SimpleAgroWorker<br/>AGROFIT e RespondeAgro"]
    E -- RESUME --> R["Retoma a tarefa em espera"]
    F & G & H & I & J & V & S & SC & K --> L["Tools que chamam<br/>os módulos"]
    L --> M["Resposta em streaming SSE"]
    AV --> M
```

| Tema | Como funciona |
|---|---|
| Modelos | O roteador (`RouterWorker`), o `TaskSnapshotWorker`, o AGROFIT e o RespondeAgro usam `claude-haiku-4-5-20251001`. Os agentes com ferramentas (`ToolsAgentFactory`), o `SimpleAgroWorker` e o agente de relatório usam `claude-sonnet-4-6`. A leitura do laudo (`safralogic.ai.ocr-model`) usa `claude-sonnet-4-6`, e o formatador (`safralogic.ai.normalization-model`) usa `claude-haiku-4-5-20251001`. O modelo padrão do cliente é `claude-haiku-4-5-20251001`. |
| Temperatura | O `application.properties` não define temperatura: desde o Spring AI 2.1, o valor é descartado com aviso nos modelos atuais. |
| Arquivo anexo | A requisição com arquivo (JPEG, PNG, WebP, GIF ou PDF) não passa pelo roteador: o `OcrWorker` lê o laudo, e o `SoilAnalysisResultFormatter` apresenta os teores em tabelas. |
| Aviso fixo do laudo | O laudo respondido no chat termina sempre com um aviso escrito no código (`SoilAnalysisResultFormatter.CONSULTATION_NOTICE`), não pelo modelo. A ferramenta `extractSoilAnalysisData` passa pelo mesmo formatador e recebe o mesmo aviso. |
| Estado do fluxo | `FlowState` por usuário em cache Caffeine (`FlowStateService`), que expira 30 minutos após a escrita (`ChatRetention.IDLE`). O roteador sabe em que fluxo a pessoa está. |
| Ações com confirmação | As ferramentas que escrevem só propõem; quem grava é o clique em `POST /ai/actions/{id}/confirm`. Detalhes, prazos e premissas: [`modules/ai/README.md`](src/main/java/com/safralogic/backend/modules/ai/README.md). |
| Ferramentas | `ProducerTools`, `FarmTools`, `FieldTools`, `OperationTools`, `SoilAnalysisTools`, `VisitTools`, `SeasonTools`, `SoilCalculationTools` e `SimpleAgroTools` chamam os módulos; o modelo não grava nada diretamente. O `SimpleAgroWorker` usa o `AgrofitWorker` e o `RespondeAgroWorker`. |
| Embrapa AgroAPI | `RespondeAgro` (perguntas técnicas) e `AGROFIT` (defensivos registrados), com um único par de credenciais e token OAuth. Timeouts de 5 s (conexão) e 20 s (leitura); a busca inteira do AGROFIT tem teto de 30 s (`agroapi.agrofit-search-budget`). |
| Memória de conversa | Session memory do Spring AI 2.1. Voltam ao prompt os últimos 40 eventos, de 10 a 20 trocas, sem cortar um turno ao meio (`ConversationMemoryAdvisors.WINDOW`). No máximo 5.000 conversas, 30 minutos de ociosidade e 8 horas de vida (`ChatRetention`, `ConversationSessionConfig`). |
| Limite por pessoa | 60 mensagens por hora por usuário, por padrão (`AiLimitProperties`; muda em `safralogic.ai.limit.messages-per-hour-per-user`). |
| Tempo de resposta do modelo | `spring.ai.anthropic.timeout=300s`, porque a leitura de laudo em PDF precisa de até 300 s. |

---

## Análise de solo e calculadora

### Extração do laudo (`soilanalysis`)

```mermaid
flowchart TD
    A["POST /fields/{id}/soil-analyses<br/>PDF"] --> B["Valida e grava no storage S3"]
    B --> C["Publica SoilAnalysisUploadedEvent"]
    C --> D["Listener assíncrono<br/>executor dedicado"]
    D --> E["PdfNormalizer<br/>regrava o PDF consistente (PDFBox)"]
    E --> F["claude-sonnet-4-6<br/>PDF nativo"]
    F -- falha --> G["PdfPageRenderer<br/>páginas a 150 DPI, até 20"]
    G --> F2["claude-sonnet-4-6<br/>imagens"]
    F --> H["ExtractedSoilReport<br/>uma camada por profundidade"]
    F2 --> H
    H --> I["Conversão de unidades<br/>(CationConcentrationConverter)"]
    I --> J{"LayerReconciler recalcula<br/>SB, CTC e V% e compara"}
    J -- diferença até 5% --> K["OK"]
    J -- diferença acima de 5% --> L["DIVERGENT"]
    J -- faltam dados --> M["NOT_POSSIBLE"]
    J -- valor fora da faixa --> O["OUT_OF_RANGE"]
    K & L & M & O --> P["SoilAnalysisExtractedEvent<br/>diagnóstico automático"]
```

O laudo em PDF pode ter até 15 MB (`SoilAnalysisPdfLimits`), o mesmo teto do anexo no chat; acima
disso, o `SoilAnalysisPdfValidator` recusa. Os 20 MB de `spring.servlet.multipart.max-file-size` só
cortam antes o pedido grande demais. O estado do laudo
começa em `PENDING` e termina em `EXTRACTED` ou `FAILED`. Depois da revisão manual de uma camada, o
laudo passa a `REVIEWED`, e uma nova extração sobre laudo revisado exige `force`. A reextração sai
por `POST /soil-analyses/{id}/extract`. O modelo usado fica gravado junto do resultado, com a versão
do prompt. O m% tem tolerância própria (a maior entre 5% e o erro de arredondamento dos teores
impressos), descrita em `LayerReconciler`.

### Calculadora (`agrocalculator`)

Cada método vive no enum `AgronomicMethod` com **nome, fórmula, fonte bibliográfica e premissas**. A
resposta da API devolve a fórmula e o manual que sustentam o número.

| Endpoint (`/agro-calculations/...`) | Método | Fórmula |
|---|---|---|
| `/soil-fertility-indices` | Índices do complexo sortivo | SB, t, T, V%, m% e PST |
| `/cation-balance` | Balanço de cátions | Ca/Mg, Ca/K, Mg/K, (Ca+Mg)/K e participação de Ca, Mg e K na CTC (Lopes & Guilherme, 2004) |
| `/liming` | Calagem pela saturação por bases | `NC = T × (V2 − V1) / 100 × 100/PRNT`, com ajuste de profundidade e superfície |
| `/liming-smp` | Calagem pelo índice SMP (RS e SC) | Tabela 5.2 do manual RS/SC de 2016, corrigida por PRNT |
| `/liming-aluminum-calcium-magnesium` | Calagem por Al e Ca+Mg (Minas Gerais) | `NC = CA + CD`, 5ª Aproximação (CFSEMG, 1999) |
| `/gypsum` | Gesso pelo teor de argila (Cerrado) | `50 × argila%` para culturas anuais, `75 × argila%` para perenes |
| `/gypsum-boletim-100` | Gesso, Boletim 100 (São Paulo) | `6 × argila (g/kg)` |
| `GET /methods` | Catálogo | Lista os métodos com fórmula e fonte |

- `SoilRegion` deriva a região da UF da fazenda (`SOUTH`, `CERRADO`, `MINAS_GERAIS`, `SAO_PAULO`,
  `UNDEFINED`) e avisa o agrônomo quando o método escolhido não é o usual da região.
- As versões sob `/fields/{fieldId}/agro-calculations/*` gravam o cálculo no histórico do talhão.
  `GET /fields/{fieldId}/agro-calculations` lista, e `DELETE /agro-calculations/{id}` remove.
  `GET /reports/soil-calculations/{id}/pdf` e `GET /reports/fields/{fieldId}/soil-calculations/csv`
  exportam.
- Sobre o laudo já lido: `POST /soil-analyses/{id}/diagnosis` (diagnóstico),
  `GET /soil-analyses/{id}/layers/{layerId}/interpretation` (classes de Ca, Mg, K, V% e m% pelo
  manual da região) e `POST /soil-analyses/{id}/layers/{layerId}/fertilization` (adubação de soja ou
  milho).
- Os testes de cálculo usam o exemplo numérico do próprio manual como oráculo.
- Backlog da expansão:
  [docs/plans/2026-09-17-backlog-calculadora-e-extracao-laudo.md](docs/plans/2026-09-17-backlog-calculadora-e-extracao-laudo.md).

---

## Clima

`GET /api/v1/weather/operation-risk?fieldId=&type=&date=` consulta a previsão do **Open-Meteo** para
a coordenada da fazenda e aplica as regras do tipo de operação (`OperationWeatherRiskAnalyzer`).
Quando a fazenda não tem coordenada, o módulo tenta a geocodificação por cidade
(`OpenMeteoGeocodingAdapter`). `GET /api/v1/weather/farms/{farmId}/forecast` devolve a previsão de 16
dias para o aplicativo guardar no aparelho.

| Item | Valor |
|---|---|
| Cache | Previsão por coordenada, arredondada a 2 casas (cerca de 1,1 km), por 15 minutos (`openmeteo.forecast-cache-minutes`, `CachedWeatherForecastPort`). Falha do provedor não é guardada. |
| Geocodificação | Candidata sem latitude ou longitude é ignorada. |
| Timeouts | 3 s de conexão e 4 s de leitura: clima é acessório e não deve travar o agendamento. |
| Disponibilidade | `availability=NO_FORECAST` fora da janela de previsão (16 dias) e `UNAVAILABLE` quando a consulta falha. Nesses casos, a ausência de risco **não** significa operação segura. |

> O plano gratuito do Open-Meteo é de uso não comercial. Para comercializar, é preciso contratar o
> plano pago ou trocar o adapter em `modules/weather/infrastructure/external`.

---

## Segurança

| Tema | Como está |
|---|---|
| Autenticação | Stateless: JWT no cabeçalho `Authorization`, validado como OAuth2 Resource Server contra o Keycloak (realm `safralogic-realm`, papéis `AGRONOMO` e `DEV`, lidos de `realm_access.roles`). Além do emissor e do prazo, o `azp` do token tem de ser o `keycloak.client-id`: token de outro cliente do realm é recusado. CSRF desabilitado, por não haver sessão nem cookie. |
| Rotas públicas (`SecurityConfig`) | `/api/v1/auth/**`, `PUT /api/v1/users/*/set-password` (primeiro acesso, com a senha temporária), `POST /api/v1/users/email-change/confirm` e `/cancel` (token de uso único) e `/actuator/health`. O Swagger e o OpenAPI só existem e só são públicos com `SWAGGER_ENABLED=true` (o padrão é desligado). As demais rotas exigem token, inclusive `/actuator/metrics`. |
| Criação de usuário | Não é pública: `POST /users`, exclusão, reativação e gestão de papéis exigem o papel `DEV` (`@PreAuthorize`). |
| Dono do recurso | As consultas e alterações recebem o `sub` do JWT. Relatórios filtram por `generated_by`, foto de visita e PDF de laudo só são servidos ao dono, e a limpeza remota só pode ser pedida pela própria conta. |
| Rate limiting | Bucket4j, por IP, por minuto, em memória: 10 em `/auth` e nas rotas de `/users` que provam credencial ou token; 15 em `/ai`, `/agent` e `POST /reports/generate`; 5 no envio de relatório por e-mail; 300 nas demais. O IP é o de `getRemoteAddr()`, nunca o `X-Forwarded-For`. Acima do limite, resposta 429. |
| CORS | Origens permitidas por `CORS_ALLOWED_ORIGINS` (lista separada por vírgula; vazio significa nenhuma origem, nunca `*`). O padrão cobre `localhost` e `127.0.0.1` nas portas de desenvolvimento. |
| Keycloak endurecido | `keycloak/realm-export.json`: senha com no mínimo 8 caracteres, diferente do nome de usuário e do e-mail; depois de 10 tentativas erradas, a conta fica bloqueada por um tempo que cresce de 60 em 60 segundos, até 15 minutos. O backend fala com o Keycloak pela conta de serviço do `safralogic-client` (papel `manage-users`), sem usuário administrador. |
| Portas locais | O `docker-compose.yml` publica todas as portas só em `127.0.0.1`; nada fica exposto na rede. |
| LGPD | CPF/CNPJ gravado como HMAC-SHA256 com *pepper* (`DOCUMENT_PEPPER`); trocar o pepper invalida os hashes existentes. Nome de usuário e e-mail só aparecem em log no nível `DEBUG`: o `PersonalDataInLogStatementsTest` lê as chamadas de log de `src/main` e falha se um dos dois aparecer em `INFO`, `WARN` ou `ERROR`. No cadastro de usuário, a mensagem da exceção também não leva o e-mail nem o texto do banco (`PersonalDataInExceptionsTest`). |
| Segredos | Só por variáveis de ambiente (`.env`, ignorado pelo git). |

---

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem e framework | Java 21, Spring Boot 4.2.0 (Web, WebFlux, Data JPA, Security, OAuth2 Resource Server, Validation, Actuator, Mail, Thymeleaf, Retry) |
| IA | Spring AI 2.1.0, Anthropic Claude (`claude-haiku-4-5-20251001` e `claude-sonnet-4-6`) |
| Identidade | Keycloak 26.0.7 (OAuth2 e OpenID Connect), Keycloak Admin Client 26.0.7 |
| Persistência | PostgreSQL 16 (aplicação), MySQL 8.4 (Keycloak), Redis 7.4 (códigos de recuperação), Caffeine (estado do chat, baldes do rate limit), Flyway |
| Arquivos | SeaweedFS (API S3, acessado pelo SDK do MinIO 8.5.9), Apache PDFBox 3.0.7 |
| Integrações | Embrapa AgroAPI (RespondeAgro, AGROFIT), Open-Meteo, Planetary Computer (NDVI) |
| Bibliotecas | MapStruct 1.6.3, Lombok 1.18.36, SpringDoc OpenAPI 3.2.0, Bucket4j 8.10.1 |
| Testes | JUnit 5, Mockito, H2 em memória |
| Infra | Docker multi-stage (usuário não-root, healthcheck), Docker Compose |

---

## Aderência ao TCC

Requisitos funcionais RF01 a RF17 e onde estão no código. A numeração e o texto dos requisitos vêm do
TCC; esta tabela só aponta as classes que os implementam.

| RF | Requisito | Implementação |
|---|---|---|
| RF01 | Cadastro e autenticação | `AuthController`, `UserController`, Keycloak, `RedisPasswordRecoveryCodeAdapter` |
| RF02 a RF04 | Produtores, fazendas, talhões | `ProducerController`, `FarmController`, `FieldController` |
| RF05 | Ciclos de cultivo | `CycleController` |
| RF06 | Operações e reagendamento | `OperationController`, regra em `Operation.reschedule` |
| RF07 | Visitas técnicas | `VisitController`, `VisitDiagnosticItem`, `SeverityLevel` |
| RF08 | Upload e storage | `S3StorageAdapter` via `StorageUploadPort` |
| RF09 | Análise de solo | `SoilAnalysisController`, `ExtractSoilAnalysisService`, `SpringAiSoilReportExtractionAdapter` |
| RF10 | Assistente de IA | `AiController` (SSE), workers e tools do módulo `ai` |
| RF11 | Relatórios PDF | `ReportController`, `RequestReportService`, `ReportType` |
| RF12 | Biblioteca agrícola | `AgriculturalLibraryController` |
| RF13 | APIs da Embrapa | `AgrofitWorker`, `RespondeAgroWorker` |
| RF14 | Previsão de chuva | `WeatherController`, `OpenMeteoForecastAdapter` |
| RF15 | Calculadora agronômica | `AgroCalculationController`, `SoilCalculationHistoryController` |
| RF16 | Geolocalização da fazenda | `PATCH /farms/{id}/location`, `Farm.updateLocation` |
| RF17 | Calagem SMP e aviso de região | `SmpLimingCalculator`, `SoilRegion` |

No código aparece também o requisito não funcional RNF07 (o PDF é montado fora da requisição),
atendido pelo fluxo de [relatórios assíncronos](#relatórios-assíncronos).

Planos e decisões de projeto ficam em [`docs/plans/`](docs/plans/) e
[`docs/superpowers/plans/`](docs/superpowers/plans/); o índice das pastas está em
[`docs/README.md`](docs/README.md).

---

## Limitações conhecidas

- Cada módulo tem o seu schema (Fase 3a) e não há FK nem associação JPA entre módulos (Fase 2), mas a
  aplicação usa um usuário de banco só para todos, e o feed do sync lê tabelas de outros módulos por
  SQL (veja [Isolamento entre módulos](#isolamento-entre-módulos-fase-2)). O usuário e o pool por
  módulo (Fase 3b) ficaram de fora por decisão de 25/11/2026: as cascatas de exclusão entre módulos
  dependem da transação única.
- O rate limit e o teto de três relatórios em geração por pessoa são conferidos em memória, por
  instância: com mais de uma réplica, cada uma conta separado. As ações pendentes do assistente também
  ficam na memória de uma réplica (veja [`modules/ai/README.md`](src/main/java/com/safralogic/backend/modules/ai/README.md)).
  Atrás de um proxy, o limite por IP só separa os clientes se `TRUSTED_PROXIES` apontar o endereço do
  proxy.
- Dez senhas erradas bloqueiam a conta por até 15 minutos: quem sabe o e-mail de alguém consegue manter
  a conta dessa pessoa bloqueada repetindo as tentativas.
- O Keycloak sobe em modo desenvolvimento (`start-dev`) no `docker-compose.yml`.
- `ReportTools` (módulo `ai`) existe, mas nenhuma `RouteDecision` leva a ela: pedir relatório pelo chat
  não está ligado. O `ReportWorker` só escreve a síntese do relatório pedido pela API
  (`ReportSynthesisPort`).
- Os testes que precisam de PostgreSQL real só rodam com `SYNC_PG_URL` definido; sem ele, são
  ignorados.
- O plano gratuito do Open-Meteo não permite uso comercial.

---

## Padrões de desenvolvimento

- **Identificadores em inglês**; mensagens, rótulos e textos para o agrônomo em português.
- **Domínio separado da persistência:** entidades de domínio sem JPA; adapters implementam as portas
  (com as exceções listadas em [Arquitetura](#arquitetura)).
- **Injeção por construtor**, um por classe, com `@RequiredArgsConstructor` e campos `final`. Código de
  produção não usa `@Autowired`; o que precisa de montagem própria nasce num `@Bean` da configuração do
  módulo. O `ConstructorInjectionTest` trava as duas regras.
- **Números:** `BigDecimal` a partir de `String`; `divide` e `setScale` com escala e `RoundingMode`.
- **Fórmulas:** toda fórmula entra em `AgronomicMethod` com nome, fórmula, fonte e premissas.
- **Testes:** para cálculo, o oráculo é o exemplo do manual, não um valor gerado pela implementação.
- **Exceções:** as exceções de negócio (47 classes que herdam de `BusinessException`) viram HTTP nos
  handlers globais de `shared/exception`.
