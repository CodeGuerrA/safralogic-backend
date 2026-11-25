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

- **Domínio sem JPA e sem framework.** Entidades e serviços de domínio são classes Java
  simples; as entidades JPA ficam em `infrastructure/repository/entity` e os mappers convertem.
  Os serviços de domínio não levam anotação do Spring: cada módulo os registra numa
  `*DomainConfig` da própria infraestrutura. As portas de listagem recebem `PageQuery` e
  devolvem `PageResult` (`shared/pagination`); `Page` e `Pageable` do Spring Data ficam da
  aplicação para fora. Um teste lê os imports de `modules/*/domain` e falha se aparecer Spring,
  Jakarta, JPA, AWS, Jackson ou Hibernate (`DomainFrameworkIndependenceTest`). O Lombok, que só
  gera código na compilação, continua no domínio.
- **Domínio sem depender das camadas de fora.** Nenhum arquivo de `modules/*/domain` importa
  `application`, `api` ou `infrastructure` (`DomainOuterLayerIndependenceTest`). Quando a
  entidade ou a calculadora recusa um dado, lança uma `DomainRuleException`
  (`shared/exception`), que não conhece HTTP: o tratador global responde 400 com a mensagem da
  chave e o chat repassa a mensagem. Erro que pede outro status continua sendo
  `BusinessException`, lançada da aplicação para fora.
- **Valores numéricos:** `BigDecimal` criado a partir de `String`, com escala e `RoundingMode`
  explícitos nas divisões dos serviços de cálculo.
- **Ports & Adapters:** o domínio declara as portas (`*Port`); a infraestrutura implementa
  (`*PersistenceAdapter`, `*QueryAdapter`, `MinioStorageAdapter`, `OpenMeteoForecastAdapter`,
  `SpringAiSoilReportExtractionAdapter`, `KeycloakIdentityProviderAdapter`,
  `RedisPasswordRecoveryCodeAdapter`).
- **Comunicação entre módulos:** por *facades* (`*ModuleFacade`), portas públicas e eventos
  Spring. As fronteiras são conferidas por testes que leem os imports de `src/main`
  (`CadastroModuleBoundariesTest`, `PlatformModuleBoundariesTest`): dependência nova entre
  módulos falha no teste. A dívida que ainda existe (relações JPA entre módulos) está listada,
  em conjunto fechado, dentro do próprio teste.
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
recebe 410 e o aplicativo refaz a carga daquela entidade. Uma rotina diária (3h30, horário de
Brasília, `SyncTombstonePurgeJob`) apaga as lápides vencidas em lotes de 5.000. Cada módulo
entrega o próprio carregador de sincronização (`*SyncConfig`), e um teste confere que toda
entidade do feed tem exatamente um. Para escrita, `shared/sync` oferece criação idempotente por
`clientRequestId` (`IdempotentCreation`, a única implementação) e `ETag` com `If-Match` opcional
em PUT e PATCH. Editar um registro que foi excluído no meio do caminho responde 404. A
limpeza remota (`POST /users/{id}/remote-wipe`) só pode ser pedida pelo dono da conta e faz o
`/auth/refresh-token` recusar o token anterior.

---

## Assistente de IA

Sistema multiagente construído com **Spring AI 1.1.8 e Anthropic Claude**. A resposta é
transmitida por **Server-Sent Events** (`Flux<String>`, WebFlux). Além do texto, o fluxo envia
os eventos `{"event":"thinking"}` e `{"event":"done"}` e, a cada ferramenta chamada,
`tool_start` seguido de `tool_done` ou `tool_error` (`ToolCalls`, a fonte única desse protocolo).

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
    F & G & H & I & J & K --> L["Tools que chamam<br/>os módulos"]
    L --> M["Resposta em streaming SSE"]
    AV --> M
```

- **Modelos** (`AiConfig`, `application.properties`): roteador, AGROFIT e RespondeAgro em
  `claude-haiku-4-5-20251001`; workers de cadastro, operação e análise de solo (cliente
  `toolsAgent`) e `SimpleAgroWorker` em `claude-sonnet-4-6`. A leitura do laudo (`ocr-model`) usa
  `claude-sonnet-4-6` e o formatador (`safralogic.ai.normalization-model`) usa
  `claude-haiku-4-5-20251001`. Temperatura 0 nos agentes.
- **Arquivo anexo:** quando a requisição traz arquivo (JPEG, PNG, WebP, GIF ou PDF), ela não
  passa pelo roteador (anexo sem tipo de arquivo é recusado com a mensagem de formato): o `OcrWorker` lê o laudo e o `SoilAnalysisResultFormatter` apresenta os
  teores em tabelas. **O laudo respondido no chat termina sempre com um aviso fixo**
  (`SoilAnalysisResultFormatter.CONSULTATION_NOTICE`, escrito no código, não pelo modelo): os
  teores são uma leitura para consulta, não passaram pela conferência com os índices do
  laboratório, e para calcular calagem, gessagem ou adubação o laudo deve ser enviado pelo talhão
  e revisado. A ferramenta `extractSoilAnalysisData` passa pelo mesmo formatador e recebe o mesmo
  aviso.
- **Estado do fluxo por usuário** (`FlowState`) em cache Caffeine, expirando 30 minutos após a
  escrita: o roteador sabe em que fluxo a pessoa está. O fluxo de cadastro termina quando a
  ferramenta grava com sucesso, e não quando o modelo escreve uma frase de conclusão.
- **Tool calling:** `ProducerTools`, `FarmTools`, `FieldTools`, `OperationTools` e
  `SoilAnalysisTools` (cliente `toolsAgent`), `SimpleAgroTools` (que usa `AgrofitWorker` e
  `RespondeAgroWorker`), `AgrofitTools` e `RespondeAgroApiTools` chamam os módulos; o modelo não
  grava nada diretamente. Criação e listagem passam pelas facades; as buscas por nome ainda
  chamam serviços dos módulos (ver "Limitações conhecidas").
- **Embrapa AgroAPI:** `RespondeAgro` (perguntas técnicas) e `AGROFIT` (defensivos registrados),
  com um único par de credenciais e token OAuth. Timeouts próprios de 5 s (conexão) e 20 s
  (leitura); a busca inteira do AGROFIT, que percorre até 10 páginas, tem teto de 30 s
  (`agroapi.agrofit-search-budget`).
- **Memória de conversa:** session memory do Spring AI 2.1 (`SessionMemoryAdvisor`), janela de 20 mensagens, 5.000 conversas no máximo, 30 min ociosa e 8 h de vida (`ChatRetention`, `ConversationSessionConfig`).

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

A previsão de cada coordenada (arredondada a 2 casas, cerca de 1,1 km) fica em cache por 15
minutos (`openmeteo.forecast-cache-minutes`, `CachedWeatherForecastPort`), para cada consulta de
risco não virar uma chamada ao provedor. Falha do provedor não é guardada: a consulta seguinte
tenta de novo. Na geocodificação, candidata sem latitude ou longitude é ignorada.

Timeouts curtos (3 s de conexão, 4 s de leitura): clima é acessório e não deve travar o
agendamento. `availability=NO_FORECAST` fora da janela de previsão (16 dias) e `UNAVAILABLE`
quando a consulta falha; nesses casos a ausência de risco **não** significa operação segura.

> O plano gratuito do Open-Meteo é de uso não comercial. Para comercializar, é preciso contratar
> o plano pago ou trocar o adapter em `modules/weather/infrastructure/external`.

---

## Segurança

- **Stateless:** JWT no cabeçalho `Authorization`, validado como OAuth2 Resource Server contra o
  Keycloak (realm `safralogic-realm`, papéis `AGRONOMO` e `DEV`, lidos de `realm_access.roles`).
  Além do emissor e do prazo, o token precisa ter sido emitido ao cliente do backend: o `azp`
  tem de ser o `keycloak.client-id`, e token de outro cliente do realm é recusado.
  CSRF desabilitado por não haver sessão nem cookie.
- **Rotas públicas** (`SecurityConfig`): `/api/v1/auth/**`, `PUT /api/v1/users/*/set-password`
  (primeiro acesso, com a senha temporária) e `/actuator/health`. O Swagger/OpenAPI só existe e
  só é público com `SWAGGER_ENABLED=true` (o padrão é desligado). As demais exigem token,
  inclusive `/actuator/metrics`. **Criar usuário não é público:** `POST /users`,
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
- **Keycloak endurecido** (`keycloak/realm-export.json`): senha com no mínimo 8 caracteres,
  diferente do nome de usuário e do e-mail; depois de 10 tentativas erradas a conta fica
  bloqueada por um tempo que cresce de 60 em 60 segundos, até 15 minutos. O backend fala com o
  Keycloak pela conta de serviço do `safralogic-client` (papel `manage-users`), sem usuário
  administrador. O `admin-cli` do realm não aceita login por senha direta. Realm importado
  antes dessas mudanças: rode
  [`docs/keycloak/harden-existing-realm.sh`](docs/keycloak/harden-existing-realm.sh).
- **Portas locais:** o `docker-compose.yml` publica todas as portas só em `127.0.0.1`; nada fica
  exposto na rede.
- **LGPD:** CPF/CNPJ gravado como HMAC-SHA256 com *pepper* (`DOCUMENT_PEPPER`); trocar o pepper
  invalida os hashes existentes. Nome de usuário e e-mail só aparecem em log no nível `DEBUG`; o
  `PersonalDataInLogStatementsTest` lê as chamadas de log de `src/main` e falha se um dos dois
  aparecer em `INFO`, `WARN` ou `ERROR`. No cadastro de usuário, a mensagem da exceção também não
  leva o e-mail nem o texto do banco (`PersonalDataInExceptionsTest`); o detalhe do erro fica
  em `DEBUG`.
- **Segredos** só por variáveis de ambiente (`.env`, ignorado pelo git).

---

## Stack

| Camada | Tecnologia |
|---|---|
| Linguagem / framework | Java 21 · Spring Boot 3.5.16 (Web, WebFlux, Data JPA, Security, OAuth2 Resource Server, Validation, Actuator, Mail, Thymeleaf, Retry) |
| IA | Spring AI 1.1.8 · Anthropic Claude (`claude-haiku-4-5-20251001` e `claude-sonnet-4-6`) |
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
   | `backend` | **8092** (container 8082) | API; Swagger em `http://localhost:8092/swagger-ui.html` com `SWAGGER_ENABLED=true` |
   | `postgres` | 5440 | banco principal |
   | `keycloak` | 8081 | console admin |
   | `keycloak-db` (MySQL) | 3310 | banco do Keycloak |
   | `redis` | 6382 | códigos de recuperação de senha |
   | `seaweedfs` | 9010 | API S3 |
   | `seaweedfs-admin` | 9011 | painel |
   | `seaweedfs-init` | n/a | cria o bucket e termina |

   As portas do host são configuráveis pela seção 0 do `.env.example` e ficam publicadas só em
   `127.0.0.1`. Para o emulador Android alcançar a API: `adb reverse tcp:8092 tcp:8092`. As
   origens de CORS dentro do Docker vêm de `CORS_ALLOWED_ORIGINS` no `.env` (o
   `docker-compose.yml` repassa a variável, com `localhost` como padrão).

4. **Keycloak: realm automático**
   O realm `safralogic-realm` (client `safralogic-client`, papéis `AGRONOMO` e `DEV`) é importado
   de `keycloak/realm-export.json` no primeiro boot (`start-dev --import-realm`). Copie o *Client
   Secret* em `http://localhost:8081` → `safralogic-realm` → Clients → `safralogic-client` →
   Credentials para `KEYCLOAK_CLIENT_SECRET` no `.env` e reinicie o backend. A porta 8081 é o
   padrão de `KEYCLOAK_PORT`. O realm já nasce com a política de senha, o bloqueio por tentativas
   e o papel `manage-users` da conta de serviço; para um realm importado antes disso, rode
   `sh docs/keycloak/harden-existing-realm.sh` (repetível).

5. **Primeiro usuário.** `POST /api/v1/users` exige o papel `DEV`, e o realm importado só traz a
   conta de serviço do client (nenhum usuário humano; o código não cria usuário na subida).
   A primeira conta com papel `DEV` precisa, portanto, ser criada no console do Keycloak (Users →
   Add user, senha em Credentials, papel em Role mapping). Uma conta criada só no Keycloak não
   passa por `UserModuleFacade.createUser`, que grava também o registro local, e mesmo assim
   serve para o bootstrap: em 11/11/2026, na stack local, uma conta `DEV` criada só no Keycloak
   entrou por `POST /auth/login` (200) e criou outra conta por `POST /users` (201). Com um
   usuário `DEV`, as demais contas saem pela API:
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

O schema muda só por **migração versionada do Flyway**, em
[`src/main/resources/db/migration`](src/main/resources/db/migration), e o Hibernate apenas confere as
entidades (`spring.jpa.hibernate.ddl-auto=validate`): entidade que mudou sem migração impede a subida.

- `V1__baseline.sql` é o schema de 25/11/2026. Banco que já tem dados e não tem histórico do Flyway recebe a
  linha de base na versão 1 (`spring.flyway.baseline-on-migrate`), sem rodar a V1; banco vazio é criado por ela.
- `V2__scripts_manuais_pendentes.sql` aplica, de forma idempotente, o que os scripts de
  [`docs/sql/`](docs/sql/) faziam e nem todo banco tinha: as unicidades parciais, o índice do feed dos
  relatórios e a retirada dos CHECK antigos de enum.
- `V3__sem_chaves_estrangeiras_entre_modulos.sql` derruba as cinco chaves estrangeiras que ligavam um módulo
  a outro, e `V4__indice_agrilibrary_no_item_diagnostico.sql` cria, sem travar a tabela, o índice da coluna que
  perdeu a chave (`spring.flyway.postgresql.transactional-lock=false` é o que deixa a V4 rodar fora de transação).
- `V5__tabelas_no_schema_do_modulo.sql` (Fase 3a) move cada tabela para o schema do seu módulo.
- Mudança nova de banco é um arquivo `V6__...` em diante, com o schema escrito (`farm.farms`, não `farms`): o
  Flyway tem conexão própria, sem o caminho dos schemas da aplicação. Migração aplicada não se edita.
- Deploy e reversão de V3 a V5 (ensaiada): [`db/rollback/README.md`](db/rollback/README.md).

**Usuários separados** ([`db/bootstrap`](db/bootstrap)): o bootstrap cria `safralogic_migrator`, dono da
estrutura e usado só pelo Flyway, e `safralogic_app`, que só lê e grava dados, com `search_path` fixo e
tempos-limite. Rode uma vez, com o superusuário, e preencha as variáveis do `.env` (veja `.env.example`):

```bash
DB_MIGRATOR_PASSWORD=... DB_APP_PASSWORD=... POSTGRES_PASSWORD=... ./db/bootstrap/bootstrap.sh
```

Sem `FLYWAY_USER` e `DB_APP_USER`, o backend continua conectando como `POSTGRES_USER`.

**Um schema por módulo** (Fase 3a): o bootstrap cria os 15 schemas com o `safralogic_migrator` como dono (e passa
a ele o schema que o Flyway já tenha criado como superusuário). O SQL nativo e os `@Formula` não levam schema:
cada conexão do pool recebe o `SET search_path` de `spring.datasource.hikari.connection-init-sql`, qualquer
que seja o usuário, e a role `safralogic_app` tem o mesmo caminho. Módulo novo com tabela entra nos dois lugares e
no bootstrap. Os scripts de
[`docs/sql/`](docs/sql/) ficam como histórico.

#### Decisões e limitações do isolamento entre módulos (Fase 2)

Um módulo não tem associação JPA nem chave estrangeira para a tabela de outro: guarda só o id (`producerId`,
`farmId`, `fieldId`, `agriLibraryId`) e a aplicação confere a referência pelas portas do módulo dono, nunca
pelo repositório JPA dele. Cada consumidor recebe a porta estreita do papel que usa (`FarmOwnershipReader`,
`OwnedFieldIdsReader`, `FieldContextReader`, `AgriLibraryByIdsReader`, entre outras) e cada porta devolve um
registro do contrato (`FarmContext`, `FieldContext`, `ProducerRef`, `AgriLibraryRef`), não a entidade do dono.
O que as chaves garantiam passou a ser conferido na criação (`CreateFarmService`, `CreateFieldService` e as
guardas de operação, safra e visita), e o `CrossModuleIntegrityWithoutForeignKeysTest` prova isso contra o
PostgreSQL: o banco aceita a linha órfã, a aplicação recusa antes de gravar.

- **Só o feed de sincronização lê tabela de outro módulo por SQL (decisão):** o `SyncFeedSource` junta `farms`,
  `fields` e `soil_analyses` de propósito, como modelo de leitura do app. As contagens de talhões por fazenda e
  de fazendas por produtor, que eram `@Formula` lendo a tabela do outro módulo, vêm agora pela porta do módulo
  dono, uma consulta por página (`FieldCountsByFarmReader`, `FarmCountsByProducerReader`). O
  `NativeSqlModuleBoundariesTest` lê todo SQL escrito à mão, `@Formula` e JPQL de `src/main` e reprova o que citar
  tabela ou entidade de outro módulo; o feed é a única exceção, com o nome escrito no teste. A contagem só é
  calculada quando vai para a resposta: o `findById` que os outros módulos usam para conferir o dono não conta
  (o GET de uma fazenda ou produtor usa `findByIdWithFieldCount`/`findByIdWithFarmCount`); os ids vão em lotes
  de 1.000 (`IdBatches`, abaixo do limite de parâmetros do driver); e a falha da porta vira o erro de leitura do
  próprio módulo (`FARM_READ_FAILED`, `PRODUCER_READ_FAILED`). A regra "o dono do talhão é o dono da fazenda" tem duas
  escritas, em Java (`FieldOwnershipAdapter`) e em SQL (`SyncFeedSource`), e o `FieldOwnershipRuleMatchesFeedTest`
  roda as duas no PostgreSQL e falha se divergirem. O feed fica em SQL porque pagina por data de alteração
  na junção; trocar pela porta traria o conjunto inteiro do usuário para a memória a cada página.
- **Mais consultas por requisição (troca consciente):** sem a junção, o dono do talhão vem de consultas
  separadas às portas dos outros módulos. Medido no `FieldOwnershipQueryCountTest`, com três fazendas e seis
  talhões, e o número não cresce com a quantidade deles: `findOwnedFieldIds` 2 consultas (ids das fazendas, ids
  dos talhões), `isFieldOwnedBy` 2 (talhão, fazenda), contexto de talhões do dono ou por ids 3 (talhões,
  fazendas, produtores). A lista de visitas do dono fez 5 (`VisitQueryAdapterOwnerListTest`; eram 3 com a
  junção), e o feed de visitas faz uma consulta à biblioteca por página, não por visita.
- **Nome de arquivo de migração em português** (`V3__sem_chaves_estrangeiras_entre_modulos`,
  `V4__indice_agrilibrary_no_item_diagnostico`): exceção consciente ao inglês técnico, no padrão do repositório
  (a `V2__scripts_manuais_pendentes` já era assim). A descrição da migração é texto para quem lê o histórico do
  Flyway, não identificador de código.

### Testes

```bash
./mvnw test
```

Medição de 11/11/2026 (`./mvnw clean test`): **1.727 testes executados, 0 falhas, 0 erros, 19
ignorados** (os 19 pedem um PostgreSQL real, ver "Limitações conhecidas"). Os testes ficam em
`src/test` (358 classes `*Test`): unitários de domínio, serviços com mocks, testes de arquitetura
que leem os imports e as chamadas de log de `src/main` (pacote `architecture`),
controllers com `MockMvc` e adapters com `@DataJpaTest` sobre H2 em memória
(`src/test/resources/application.properties`). Os testes marcados com o grupo `llm`, que chamam
o modelo de verdade, ficam fora da execução padrão (`surefire.excludedGroups=llm` no `pom.xml`);
para rodá-los: `./mvnw test -Dgroups=llm -Dsurefire.excludedGroups=`.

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

- Cada módulo tem o seu schema (Fase 3a) e não há FK nem associação JPA entre módulos (Fase 2), mas a
  aplicação usa um usuário de banco só para todos, e o feed do sync lê tabelas de outros módulos por SQL (veja
  "Decisões e limitações do isolamento entre módulos"). O usuário e o pool por módulo (Fase 3b) ficaram de fora
  por decisão (25/11/2026): o registro de eventos do Spring Modulith liga-se a um DataSource só, e as 8 cascatas
  de exclusão entre módulos perderiam a transação única, sem ganho que pague isso num sistema com uma aplicação.
- O rate limit e o teto de três relatórios em geração por pessoa são conferidos em memória, por
  instância: com mais de uma réplica, cada uma conta separado. Atrás de um proxy, o limite por
  IP só separa os clientes se `TRUSTED_PROXIES` apontar o endereço do proxy.
- Dez senhas erradas bloqueiam a conta por até 15 minutos: quem sabe o e-mail de alguém consegue
  manter a conta dessa pessoa bloqueada repetindo as tentativas.
- A troca do próprio e-mail não pede confirmação pelo endereço novo nem a senha atual.
- Os agentes do chat que gravam dados (produtor, fazenda, talhão, operação, laudo) compartilham
  a mesma memória de conversa por pessoa: um texto malicioso dentro de um laudo lido pode
  influenciar um pedido posterior dela. O alcance fica restrito aos dados da própria pessoa.
- O Keycloak sobe em modo desenvolvimento (`start-dev`) no `docker-compose.yml`.
- `ReportTools` (módulo `ai`) existe, mas o `AiService` não roteia nenhuma categoria para ela;
  pedir relatório pelo chat não está ligado. O `ReportWorker` só escreve a síntese do relatório
  pedido pela API (`ReportSynthesisPort`).
- As ferramentas de cadastro do chat ainda chamam direto alguns serviços de busca dos módulos
  (`SearchProducerService`, `SearchFarmByNameService`, `FindFarmsByUserIdService`,
  `FindAllProducerDetailsService`, `FindFieldByFarmNameService`) e a porta `CycleFindPort`,
  porque as facades não oferecem a operação equivalente.
- A validação por tipo de operação existe só nas ferramentas do chat, não na API REST.
- Edição simultânea do mesmo registro sem `If-Match`: vale a última gravação. Finalizar uma
  operação enquanto outra requisição a edita ainda pode regravar `PENDING`.
- A foto removida de uma visita sai do storage depois do commit, sem repetição: se o storage
  falhar nessa hora, o objeto fica órfão e o caso é registrado em WARN.
- Os testes que precisam de PostgreSQL real só rodam com `SYNC_PG_URL` definido; sem ele são
  ignorados.
- O plano gratuito do Open-Meteo não permite uso comercial.

---

## Padrões de desenvolvimento

- **Identificadores em inglês**; mensagens, rótulos e textos para o agrônomo em português.
- **Domínio separado da persistência:** entidades de domínio sem JPA; adapters implementam as
  portas (com as exceções listadas em "Arquitetura").
- **Injeção por construtor**, um por classe, com `@RequiredArgsConstructor` e campos `final`.
  Código de produção não usa `@Autowired`; o que precisa de montagem própria nasce num `@Bean`
  da configuração do módulo. O `ConstructorInjectionTest` trava as duas regras.
- **Nomenclatura de contratos:** `*Request` / `*Response`; o módulo `reports` ainda mantém
  `*DTO`.
- **Números:** `BigDecimal` a partir de `String`; `divide` e `setScale` com escala e
  `RoundingMode`.
- **Fórmulas:** toda fórmula entra em `AgronomicMethod` com nome, fórmula, fonte e premissas.
- **Testes:** para cálculo, o oráculo é o exemplo do manual, não um valor gerado pela
  implementação.
- **Exceções:** as exceções de negócio (32 classes) herdam de `BusinessException` e viram HTTP
  nos handlers globais de `shared/exception`.
