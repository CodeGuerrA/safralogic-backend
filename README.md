# SafraLogic Backend

API REST do **SafraLogic, Plataforma de Gestão Agropecuária Inteligente**, desenvolvida como
Trabalho de Conclusão de Curso em Engenharia de Software (Faculdade SENAI Fatesg) por Carlos
Garcia, Guilherme Rubatto e Yuri Dourado.

O sistema apoia o agrônomo e o consultor técnico na rotina da propriedade rural: cadastro de
produtores, fazendas e talhões; ciclos de cultivo, operações e visitas a campo; leitura
automática de laudos de análise de solo; calculadora agronômica que devolve a fórmula e a fonte
de cada resultado; relatórios em PDF; risco climático das operações; sincronização para o
aplicativo funcionar sem sinal; e um assistente por chat que executa parte dessas tarefas em
linguagem natural, apoiado nas bases públicas da Embrapa.

O frontend web vive em um repositório separado (`safralogic-frontend`).

Este documento descreve o estado do código nesta branch. Onde algo ainda não é o ideal, o texto
diz (seções "Banco de dados" e "Limitações conhecidas").

---

## Arquitetura

**Monólito modular com Arquitetura Hexagonal (Ports & Adapters).** Cada módulo é um contexto
delimitado com quatro camadas:

```
modules/<modulo>/
├── api/            controller, dto (request/response), mapper  → borda HTTP
├── application/    facade, service, listener, event, exception → casos de uso
├── domain/         entity, enums, port, service, dto           → regras de negócio
└── infrastructure/ repository/{entity,adapter,mapper}, external → JPA, S3, Keycloak, APIs
```

Alguns módulos têm pastas a mais (`sync/domain/model`, `weather/infrastructure/config`,
`soilanalysis/infrastructure/pdf`), mas a divisão em quatro camadas é a mesma.

- **Domínio sem JPA e quase sem Spring.** Entidades e serviços de domínio são classes Java
  simples; as entidades JPA ficam em `infrastructure/repository/entity` e os mappers convertem.
  Duas exceções reais: as portas de listagem (`FarmListPort`, `FieldListPort` e outras 8) usam
  `Page` e `Pageable` do Spring Data, e `OperationWeatherRiskAnalyzer` (módulo `weather`) é
  anotado com `@Service`.
- **Valores numéricos:** `BigDecimal` criado a partir de `String`, com escala e `RoundingMode`
  explícitos nas divisões dos serviços de cálculo.
- **Ports & Adapters:** o domínio declara as portas (`*Port`); a infraestrutura implementa
  (`*PersistenceAdapter`, `*QueryAdapter`, `MinioStorageAdapter`, `OpenMeteoForecastAdapter`,
  `SpringAiSoilReportExtractionAdapter`, `KeycloakIdentityProviderAdapter`,
  `RedisPasswordRecoveryCodeAdapter`).
- **Comunicação entre módulos:** por *facades* (`*ModuleFacade`) e por eventos Spring.
- **Exclusão lógica:** flag `active` com `@SQLRestriction("active = true")` em 7 entidades JPA:
  agrilibrary, farm, field, operation, producer, user e visit.
- **Mapeamento:** MapStruct (28 mappers, gerados em compilação).
- **`shared/`:** segurança (`SecurityConfig`, `JwtAuthConverter`, `RateLimitingFilter`), handlers
  globais de exceção, utilitários e o suporte à sincronização (`shared/sync`: criação idempotente,
  `ETag`/`If-Match`).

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
usam `@EventListener` simples (síncrono, na mesma thread e na mesma transação): se qualquer etapa
da cascata falhar, a exclusão inteira volta. Ao excluir um talhão, a safra em andamento é
encerrada (`CloseActiveCycleByFieldIdService`, sem cobrar visitas abertas nem operações
pendentes) e as operações dele são desativadas. Visitas e laudos não mudam.

### Módulos e rotas

Todas as rotas ficam sob `/api/v1`. Documentação interativa em `/swagger-ui.html`.

| Módulo | Responsabilidade | Rotas principais |
|---|---|---|
| `user` | Usuários, login, renovação de token, logout, recuperação de senha por código com TTL (Redis), e-mail, papéis, limpeza remota do aparelho | `/auth/*`, `/users/*`, `POST /users/{id}/remote-wipe` |
| `producer` | Produtores rurais; CPF/CNPJ gravado como hash HMAC-SHA256 | `/producers`, `/producers/search` |
| `farm` | Fazendas do produtor, com latitude e longitude | `/farms`, `PATCH /farms/{id}/location` |
| `field` | Talhões da fazenda (área, cultura, tipo de solo), com restauração | `/fields`, `POST /fields/{id}/restore` |
| `cycle` | Ciclos de cultivo por talhão (`ACTIVE` / `COMPLETED`) | `/fields/{id}/cycles`, `PUT /cycles/{id}/finalize` |
| `operation` | Operações (`PLANTING`, `SPRAYING`, `FERTILIZING`, `HARVESTING`, `LIMING`, `OTHER`), status `PENDING` / `COMPLETED`; reagendamento recusado para operação concluída; reabertura de concluída | `/operations`, `PATCH /operations/{id}/reschedule`, `PUT /operations/{id}/finalize`, `PUT /operations/{id}/reopen` |
| `visit` | Visitas técnicas com diagnóstico, itens por severidade (`SeverityLevel`) e fotos | `/fields/{id}/visits`, `/visits/{id}/photos`, `/visits/photos/{objectKey}` |
| `soilanalysis` | Upload do laudo em PDF, extração automática em camadas, revisão manual de camada | `/fields/{id}/soil-analyses`, `/soil-analyses/{id}/layers`, `POST /soil-analyses/{id}/extract` |
| `agrocalculator` | Calculadora agronômica, histórico de cálculos por talhão, diagnóstico, interpretação e adubação por camada do laudo | `/agro-calculations/*`, `/fields/{id}/agro-calculations/*`, `/soil-analyses/{id}/diagnosis` |
| `reports` | Relatórios em PDF (`VISIT`, `MANAGEMENT`, `FULL_SEASON`), geração assíncrona, exportação de cálculos de solo | `POST /reports/generate`, `/reports/{id}`, `/reports/{id}/pdf` |
| `agrilibrary` | Biblioteca de pragas, doenças e deficiências (`PEST`, `DISEASE`, `DEFICIENCY`) por usuário | `/agricultural-libraries` |
| `weather` | Risco climático de uma operação e previsão de 16 dias da fazenda | `/weather/operation-risk`, `/weather/farms/{id}/forecast` |
| `ai` | Assistente por chat com streaming SSE e *tool calling* | `POST /ai/stream` |
| `sync` | Feed de mudanças por entidade para o aplicativo offline | `GET /sync/changes/{entity}` |
| `storage` | Object storage S3 (SeaweedFS, pelo SDK do MinIO) para fotos, laudos e relatórios; sem controller, só portas usadas por `visit`, `soilanalysis` e `reports` | n/a |

### Relatórios assíncronos

`POST /reports/generate` não monta o PDF na requisição. Ele grava o pedido com status
`GENERATING` e responde **202 Accepted** com o cabeçalho `Location` apontando para
`GET /api/v1/reports/{id}`. A geração roda no pool `reportTaskExecutor` (4 threads, fila de 50)
e o pedido termina em `READY` ou `FAILED` (com um `ReportFailureCode`: `GENERATION_ERROR`,
`STORAGE_UNAVAILABLE`, `SYSTEM_BUSY`, `INTERRUPTED`). O arquivamento do PDF no storage é
retentado 3 vezes. Cada pessoa pode ter no máximo **3 relatórios em geração** ao mesmo tempo
(`MAX_GENERATING_PER_OWNER`); acima disso o pedido é recusado. Na subida da aplicação, relatório
preso em `GENERATING` há mais de 10 minutos é marcado como `FAILED` com `INTERRUPTED`
(`InterruptedReportsRecovery`).

### Sincronização para o aplicativo offline

O módulo `sync` expõe `GET /api/v1/sync/changes/{entity}` com cursor e paginação (`limit`
padrão 200, máximo 500). As entidades são `library`, `producers`, `farms`, `fields`, `cycles`,
`operations`, `visits`, `soil-analyses`, `soil-analysis-layers`, `soil-calculations` e `reports`.
Exclusões chegam como lápides (`sync_tombstones`) guardadas por 180 dias; cursor mais velho
recebe 410 e o aplicativo refaz a carga daquela entidade. Para escrita, `shared/sync` oferece
criação idempotente por `clientRequestId` e `ETag` com `If-Match` opcional em PUT e PATCH. A
limpeza remota (`POST /users/{id}/remote-wipe`) só pode ser pedida pelo dono da conta e faz o
`/auth/refresh-token` recusar o token anterior.

---

## Assistente de IA

Sistema multiagente construído com **Spring AI 1.1.3 e Anthropic Claude**. A resposta é
transmitida por **Server-Sent Events** (`Flux<String>`, WebFlux). Além do texto, o fluxo envia
os eventos `{"event":"thinking"}` e `{"event":"done"}`.

```mermaid
flowchart TD
    A["POST /api/v1/ai/stream<br/>message + arquivo opcional"] --> B{"Tem arquivo?"}
    B -- sim --> C["OcrWorker<br/>lê o laudo (PDF ou imagem)"]
    C --> N["SoilAnalysisResultFormatter<br/>formata a tabela"]
    N --> AV["Aviso fixo:<br/>leitura para consulta"]
    B -- não --> D["RouterWorker<br/>claude-haiku-4-5 · temp 0"]
    D --> E{"Categoria"}
    E -- PRODUCER --> F["ProducerWorker"]
    E -- FARM --> G["FarmWorker"]
    E -- FIELD --> H["FieldWorker"]
    E -- OPERATION --> I["OperationWorker"]
    E -- SOIL_ANALYSIS --> J["SoilAnalysisWorker"]
    E -- SIMPLE_AGRO --> K["SimpleAgroWorker<br/>AGROFIT + RespondeAgro"]
    F & G & H & I & J & K --> L["Tools que chamam<br/>as facades dos módulos"]
    L --> M["Resposta em streaming SSE"]
    AV --> M
```

- **Modelos** (`AiConfig`, `application.properties`): roteador, AGROFIT e RespondeAgro em
  `claude-haiku-4-5-20251001`; workers de cadastro, operação e análise de solo (cliente
  `toolsAgent`) e `SimpleAgroWorker` em `claude-sonnet-4-6`. A leitura do laudo (`ocr-model`) usa
  `claude-sonnet-4-6` e o formatador (`safralogic.ai.normalization-model`) usa
  `claude-haiku-4-5-20251001`. Temperatura 0 nos agentes.
- **Arquivo anexo:** quando a requisição traz arquivo (JPEG, PNG, WebP, GIF ou PDF), ela não
  passa pelo roteador: o `OcrWorker` lê o laudo e o `SoilAnalysisResultFormatter` apresenta os
  teores em tabelas. **O laudo respondido no chat termina sempre com um aviso fixo**
  (`SoilAnalysisResultFormatter.CONSULTATION_NOTICE`, escrito no código, não pelo modelo): os
  teores são uma leitura para consulta, não passaram pela conferência com os índices do
  laboratório, e para calcular calagem, gessagem ou adubação o laudo deve ser enviado pelo talhão
  e revisado. A ferramenta `extractSoilAnalysisData` passa pelo mesmo formatador e recebe o mesmo
  aviso.
- **Estado do fluxo por usuário** (`FlowState`) em cache Caffeine, expirando 30 minutos após a
  escrita: o roteador sabe em que fluxo a pessoa está.
- **Tool calling:** `ProducerTools`, `FarmTools`, `FieldTools`, `OperationTools` e
  `SoilAnalysisTools` (cliente `toolsAgent`), `SimpleAgroTools` (que usa `AgrofitWorker` e
  `RespondeAgroWorker`), `AgrofitTools` e `RespondeAgroApiTools` chamam as facades dos módulos; o
  modelo não grava nada diretamente.
- **Embrapa AgroAPI:** `RespondeAgro` (perguntas técnicas) e `AGROFIT` (defensivos registrados),
  com um único par de credenciais e token OAuth. Timeouts próprios de 5 s (conexão) e 20 s
  (leitura).
- **Memória de conversa:** janela de 20 mensagens (`MessageWindowChatMemory`).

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
    J -- diferença ≤ 5% --> K["OK"]
    J -- diferença > 5% --> L["DIVERGENT"]
    J -- faltam dados --> M["NOT_POSSIBLE"]
    J -- valor fora da faixa --> O["OUT_OF_RANGE"]
    K & L & M & O --> P["SoilAnalysisExtractedEvent<br/>diagnóstico automático"]
```

O upload aceita arquivos de até 20 MB (`spring.servlet.multipart.max-file-size`). O estado do
laudo é `PENDING → EXTRACTED | FAILED`; depois da revisão manual de uma camada o laudo passa a
`REVIEWED`, e uma nova extração sobre laudo revisado exige `force`. A reextração é feita por
`POST /soil-analyses/{id}/extract`. O modelo usado fica gravado junto do resultado, junto com a
versão do prompt. O m% tem tolerância própria (a maior entre 5% e o erro de arredondamento dos
teores impressos), descrita em `LayerReconciler`.

### Calculadora (`agrocalculator`)

Cada método vive no enum `AgronomicMethod` com **nome, fórmula, fonte bibliográfica e
premissas**; a resposta da API devolve a fórmula e o manual que sustentam o número.

| Endpoint (`/agro-calculations/...`) | Método | Fórmula |
|---|---|---|
| `/soil-fertility-indices` | Índices do complexo sortivo | SB, t, T, V%, m% e PST |
| `/cation-balance` | Balanço de cátions | Ca/Mg, Ca/K, Mg/K, (Ca+Mg)/K e participação de Ca, Mg e K na CTC (Lopes & Guilherme, 2004) |
| `/liming` | Calagem pela saturação por bases | `NC = T × (V2 − V1) / 100 × 100/PRNT`, com ajuste de profundidade e superfície |
| `/liming-smp` | Calagem pelo índice SMP (RS e SC) | Tabela 5.2 do manual RS/SC de 2016, corrigida por PRNT |
| `/liming-aluminum-calcium-magnesium` | Calagem por Al e Ca+Mg (Minas Gerais) | `NC = CA + CD`, 5ª Aproximação (CFSEMG, 1999) |
| `/gypsum` | Gesso pelo teor de argila (Cerrado) | `50 × argila%` (anuais) · `75 × argila%` (perenes) |
| `/gypsum-boletim-100` | Gesso, Boletim 100 (São Paulo) | `6 × argila (g/kg)` |
| `GET /methods` | Catálogo | Lista os métodos com fórmula e fonte |

- `SoilRegion` deriva a região da UF da fazenda (`SOUTH`, `CERRADO`, `MINAS_GERAIS`,
  `SAO_PAULO`, `UNDEFINED`) e avisa o agrônomo quando o método escolhido não é o usual da região.
- As versões sob `/fields/{fieldId}/agro-calculations/*` gravam o cálculo no histórico do
  talhão; `GET /fields/{fieldId}/agro-calculations` lista e `DELETE /agro-calculations/{id}`
  remove. `GET /reports/soil-calculations/{id}/pdf` e
  `GET /reports/fields/{fieldId}/soil-calculations/csv` exportam.
- Sobre o laudo já lido: `POST /soil-analyses/{id}/diagnosis` (diagnóstico),
  `GET /soil-analyses/{id}/layers/{layerId}/interpretation` (classes de Ca, Mg, K, V% e m% pelo
  manual da região) e `POST /soil-analyses/{id}/layers/{layerId}/fertilization` (adubação de soja
  ou milho).
- Os testes de cálculo usam o exemplo numérico do próprio manual como oráculo.
- Backlog da expansão: [docs/plans/2026-09-17-backlog-calculadora-e-extracao-laudo.md](docs/plans/2026-09-17-backlog-calculadora-e-extracao-laudo.md).

---

## Clima

`GET /api/v1/weather/operation-risk?fieldId=&type=&date=` consulta a previsão do
**Open-Meteo** para a coordenada da fazenda e aplica as regras do tipo de operação
(`OperationWeatherRiskAnalyzer`). Quando a fazenda não tem coordenada, o módulo tenta a
geocodificação por cidade (`OpenMeteoGeocodingAdapter`). `GET /api/v1/weather/farms/{farmId}/forecast`
devolve a previsão de 16 dias para o aplicativo guardar no aparelho.

Timeouts curtos (3 s de conexão, 4 s de leitura): clima é acessório e não deve travar o
agendamento. `availability=NO_FORECAST` fora da janela de previsão (16 dias) e `UNAVAILABLE`
quando a consulta falha; nesses casos a ausência de risco **não** significa operação segura.

> O plano gratuito do Open-Meteo é de uso não comercial. Para comercializar, é preciso contratar
> o plano pago ou trocar o adapter em `modules/weather/infrastructure/external`.

---

## Segurança

- **Stateless:** JWT no cabeçalho `Authorization`, validado como OAuth2 Resource Server contra o
  Keycloak (realm `safralogic-realm`, papéis `AGRONOMO` e `DEV`, lidos de `realm_access.roles`).
  CSRF desabilitado por não haver sessão nem cookie.
- **Rotas públicas** (`SecurityConfig`): `/api/v1/auth/**`, `PUT /api/v1/users/*/set-password`
  (primeiro acesso, com a senha temporária), Swagger/OpenAPI e `/actuator/health`. As demais
  exigem token, inclusive `/actuator/metrics`. **Criar usuário não é público:** `POST /users`,
  exclusão, reativação e gestão de papéis exigem o papel `DEV` (`@PreAuthorize`).
- **Dono do recurso:** as consultas e alterações recebem o `sub` do JWT; por exemplo, relatórios
  filtram por `generated_by`, foto de visita e PDF de laudo só são servidos ao dono, e a limpeza
  remota só pode ser pedida pela própria conta.
- **Rate limiting (Bucket4j, por IP, por minuto, em memória):** 10 em `/auth` e `/users`; 15 em
  `/ai`, `/agent` e `POST /reports/generate`; 300 nas demais rotas. O IP é o de
  `getRemoteAddr()`, nunca o `X-Forwarded-For`. Acima do limite, resposta 429.
- **CORS:** origens permitidas por `CORS_ALLOWED_ORIGINS` (lista separada por vírgula; vazio
  significa nenhuma origem, nunca `*`). O padrão cobre `localhost` e `127.0.0.1` nas portas de
  desenvolvimento.
- **LGPD:** CPF/CNPJ gravado como HMAC-SHA256 com *pepper* (`DOCUMENT_PEPPER`); trocar o pepper
  invalida os hashes existentes.
- **Segredos** só por variáveis de ambiente (`.env`, ignorado pelo git).

---

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem / framework | Java 21 · Spring Boot 3.5.8 (Web, WebFlux, Data JPA, Security, OAuth2 Resource Server, Validation, Actuator, Mail, Thymeleaf, Retry) |
| IA | Spring AI 1.1.3 · Anthropic Claude (`claude-haiku-4-5-20251001` e `claude-sonnet-4-6`) |
| Identidade | Keycloak 26.0.7 (OAuth2 / OpenID Connect) + Keycloak Admin Client 26.0.7 |
| Persistência | PostgreSQL 16 (aplicação) · MySQL 8.4 (Keycloak) · Redis 7.4 (códigos de recuperação) · Caffeine (estado do chat, baldes do rate limit) |
| Arquivos | SeaweedFS (API S3, acessado pelo SDK do MinIO 8.5.9) · Apache PDFBox 3.0.7 |
| Integrações | Embrapa AgroAPI (RespondeAgro, AGROFIT) · Open-Meteo |
| Bibliotecas | MapStruct 1.6.3 · Lombok 1.18.36 · SpringDoc OpenAPI 2.8.16 · Bucket4j 8.10.1 |
| Testes | JUnit 5 · Mockito · H2 em memória |
| Infra | Docker multi-stage (usuário não-root, healthcheck) · Docker Compose |

---

## Como executar

### Pré-requisitos
- Docker e Docker Compose
- Java 21 e Maven (o repositório traz o `./mvnw`), só para rodar fora do Docker
- Chave da API Anthropic e credenciais da AgroAPI Embrapa (a aplicação não sobe sem
  `ANTHROPIC_API_KEY`)

### Passo a passo

1. **Clone o repositório**
   ```bash
   git clone https://github.com/CodeGuerrA/safralogic-backend.git
   ```

2. **Configure as variáveis de ambiente**
   ```bash
   cp .env.example .env
   ```
   Preencha as variáveis marcadas `[OBRIGATÓRIA]` no `.env.example`: senhas do PostgreSQL, do
   MySQL e do admin do Keycloak, `KEYCLOAK_CLIENT_SECRET`, `ANTHROPIC_API_KEY`, as credenciais da
   AgroAPI e as de SMTP. O arquivo está organizado em 10 seções (0 a 9): portas, PostgreSQL,
   Keycloak, SMTP, Anthropic, AgroAPI, Redis, SeaweedFS, LGPD (`DOCUMENT_PEPPER`) e CORS.

3. **Suba a stack completa**
   ```bash
   docker compose up -d
   ```

   | Serviço | Porta no host | Observação |
   |---|---|---|
   | `backend` | **8092** (container 8082) | API + Swagger (`http://localhost:8092/swagger-ui.html`) |
   | `postgres` | 5440 | banco principal |
   | `keycloak` | 8081 | console admin |
   | `keycloak-db` (MySQL) | 3310 | banco do Keycloak |
   | `redis` | 6382 | códigos de recuperação de senha |
   | `seaweedfs` | 9010 | API S3 |
   | `seaweedfs-admin` | 9011 (só em `127.0.0.1`) | painel |
   | `seaweedfs-init` | n/a | cria o bucket e termina |

   As portas do host são configuráveis pela seção 0 do `.env.example`. O serviço `backend` do
   `docker-compose.yml` não repassa `CORS_ALLOWED_ORIGINS` ao container: para mudar as origens
   permitidas dentro do Docker, é preciso acrescentar a variável ao bloco `environment` do
   `backend`.

4. **Keycloak: realm automático**
   O realm `safralogic-realm` (client `safralogic-client`, papéis `AGRONOMO` e `DEV`) é importado
   de `keycloak/realm-export.json` no primeiro boot (`start-dev --import-realm`). Copie o *Client
   Secret* em `http://localhost:8081` → `safralogic-realm` → Clients → `safralogic-client` →
   Credentials para `KEYCLOAK_CLIENT_SECRET` no `.env` e reinicie o backend.

5. **Primeiro usuário.** `POST /api/v1/users` exige o papel `DEV`, e o realm importado só traz a
   conta de serviço do client (nenhum usuário humano; o código não cria usuário na subida).
   A primeira conta com papel `DEV` precisa, portanto, ser criada no console do Keycloak (Users →
   Add user, senha em Credentials, papel em Role mapping). Uma conta criada só no Keycloak não
   passa por `UserModuleFacade.createUser`, que grava também o registro local; esse caminho de
   bootstrap não foi exercitado ao escrever este documento. Com um usuário `DEV`, as demais
   contas saem pela API:
   ```bash
   curl -X POST http://localhost:8092/api/v1/users \
     -H "Authorization: Bearer <token de um usuário DEV>" \
     -H "Content-Type: application/json" \
     -d '{"firstName":"Joao","lastName":"Silva","email":"joao@exemplo.com"}'
   ```
   A senha temporária vai por e-mail (SMTP configurado); o primeiro acesso a define em
   `PUT /api/v1/users/{id}/set-password`.

6. **Alternativa: backend fora do Docker**
   ```bash
   docker compose up -d postgres keycloak keycloak-db redis seaweedfs seaweedfs-init
   ./mvnw spring-boot:run
   ```
   Nesse modo a API sobe em **8082** e as variáveis do `.env` precisam estar exportadas no shell.

### Banco de dados

O PostgreSQL é mantido pelo Hibernate com **`spring.jpa.hibernate.ddl-auto=update`**
(`application.properties`): as tabelas e colunas novas são criadas na subida da aplicação. Não
há Flyway nem Liquibase neste repositório. O que o `update` não faz (remover constraint antiga,
criar índice com expressão, preencher dados antigos, limpar lápides) fica em scripts SQL manuais
em [`docs/sql/`](docs/sql/), que devem ser executados à mão em cada banco já existente:

| Script | Para que serve |
|---|---|
| `2026-11-report-status.sql` | colunas de status do relatório assíncrono e índice do feed |
| `2026-11-producer-unique-per-account.sql` | CPF/CNPJ e e-mail do produtor únicos por conta |
| `2026-11-sync-backfill-created-at.sql` | datas das linhas antigas para o feed de sincronização |
| `2026-11-sync-feed-indexes.sql` | índices do feed `/sync/changes/{entity}` |
| `2026-11-sync-tombstones-purge.sql` | limpeza das lápides com mais de 180 dias |
| `2026-11-orphan-operations-and-legacy-diagnosis.sql` | correção de dados deixados por bugs já corrigidos |

Bancos criados antes de 18/09/2026 também carregam uma `CHECK` antiga na coluna
`soil_calculations.method` que o `update` não remove; rode uma vez:

```sql
ALTER TABLE soil_calculations DROP CONSTRAINT soil_calculations_method_check;
```

### Testes

```bash
./mvnw test
```

Medição de 09/11/2026 (`./mvnw test`): **1.421 testes executados, 0 falhas, 18 ignorados.** Os
testes ficam em `src/test` (257 classes `*Test`): unitários de domínio, serviços com mocks,
controllers com `MockMvc` e adapters com `@DataJpaTest` sobre H2 em memória
(`src/test/resources/application.properties`). Os testes marcados com o grupo `llm`, que chamam
o modelo de verdade, ficam fora da execução padrão (`surefire.excludedGroups=llm` no `pom.xml`);
para rodá-los: `./mvnw test -Dgroups=llm -Dsurefire.excludedGroups=`. A suíte não foi
reexecutada ao escrever este documento.

---

## Aderência ao TCC

Requisitos funcionais RF01 a RF17 e onde estão no código. A numeração e o texto dos requisitos
vêm do TCC; esta tabela só aponta as classes que os implementam.

| RF | Requisito | Implementação |
|---|---|---|
| RF01 | Cadastro e autenticação | `AuthController`, `UserController`, Keycloak, `RedisPasswordRecoveryCodeAdapter` |
| RF02 a RF04 | Produtores, fazendas, talhões | `ProducerController`, `FarmController`, `FieldController` |
| RF05 | Ciclos de cultivo | `CycleController` |
| RF06 | Operações e reagendamento | `OperationController`, regra em `Operation.reschedule` |
| RF07 | Visitas técnicas | `VisitController`, `VisitDiagnosticItem`, `SeverityLevel` |
| RF08 | Upload e storage | `MinioStorageAdapter` via `StorageUploadPort` |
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
atendido pelo fluxo de relatórios assíncronos descrito acima.

Planos e decisões de projeto ficam em [`docs/plans/`](docs/plans/) e
[`docs/superpowers/plans/`](docs/superpowers/plans/).

---

## Limitações conhecidas

- O schema depende de `ddl-auto=update` mais scripts manuais; não há migração versionada.
- O rate limit é em memória e por instância: com mais de uma réplica, cada uma conta separado.
- O Keycloak sobe em modo desenvolvimento (`start-dev`) no `docker-compose.yml`.
- `ReportWorker` e `ReportTools` (módulo `ai`) existem, mas o `AiService` não roteia nenhuma
  categoria para eles; o relatório pelo chat não está ligado.
- O plano gratuito do Open-Meteo não permite uso comercial.

---

## Padrões de desenvolvimento

- **Identificadores em inglês**; mensagens, rótulos e textos para o agrônomo em português.
- **Domínio separado da persistência:** entidades de domínio sem JPA; adapters implementam as
  portas (com as exceções listadas em "Arquitetura").
- **Injeção por construtor** com `@RequiredArgsConstructor`.
- **Nomenclatura de contratos:** `*Request` / `*Response`; o módulo `reports` ainda mantém
  `*DTO`.
- **Números:** `BigDecimal` a partir de `String`; `divide` e `setScale` com escala e
  `RoundingMode`.
- **Fórmulas:** toda fórmula entra em `AgronomicMethod` com nome, fórmula, fonte e premissas.
- **Testes:** para cálculo, o oráculo é o exemplo do manual, não um valor gerado pela
  implementação.
- **Exceções:** as exceções de negócio (31 classes) herdam de `BusinessException` e viram HTTP
  nos handlers globais de `shared/exception`.
