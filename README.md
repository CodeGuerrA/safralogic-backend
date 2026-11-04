# 🌱 SafraLogic Backend

[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=alert_status)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)
[![Security Rating](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=security_rating)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)
[![Bugs](https://sonarcloud.io/api/project_badges/measure?project=CodeGuerrA_safralogic-backend&metric=bugs)](https://sonarcloud.io/summary/new_code?id=CodeGuerrA_safralogic-backend)

API REST do **SafraLogic — Plataforma de Gestão Agropecuária Inteligente**, Trabalho de
Conclusão de Curso em Engenharia de Software (Faculdade SENAI Fatesg) de Carlos Garcia,
Guilherme Rubatto e Yuri Dourado.

O sistema apoia o agrônomo e o consultor técnico na rotina da propriedade rural: cadastro de
produtores, fazendas e talhões; ciclos de cultivo, operações e visitas a campo; leitura
automática de laudos de análise de solo; calculadora agronômica com fórmula e fonte de cada
resultado; relatórios em PDF; risco climático das operações; e um assistente por chat que
executa essas tarefas em linguagem natural, apoiado nas bases públicas da Embrapa.

O frontend web vive em um repositório separado (`safralogic-frontend`).

---

## 🏛️ Arquitetura

**Monólito modular com Arquitetura Hexagonal (Ports & Adapters).** Cada módulo é um
bounded context com as mesmas quatro camadas:

```
modules/<modulo>/
├── api/            controller, dto (request/response), mapper  → borda HTTP
├── application/    facade, service, listener, exception        → casos de uso
├── domain/         entity, enums, port, service, dto           → regras puras (sem Spring/JPA)
└── infrastructure/ repository/{entity,adapter,mapper}, external → JPA, S3, Keycloak, APIs
```

- **Domínio puro:** entidades e serviços de domínio são POJOs; `BigDecimal` criado a partir de
  `String`, com escala e `RoundingMode` explícitos em toda divisão.
- **Ports & Adapters:** o domínio declara as portas (`*Port`); a infraestrutura implementa
  (`*PersistenceAdapter`, `MinioStorageAdapter`, `OpenMeteoForecastAdapter`,
  `SpringAiSoilReportExtractionAdapter`).
- **Comunicação entre módulos:** por *facades* (`*ModuleFacade`) e por eventos Spring —
  `ProducerDeletedEvent → farm`, `FarmDeletedEvent → field`, `FieldDeletedEvent → operation`,
  `UserDeletedEvent → producer/agrilibrary`, `SoilAnalysisUploadedEvent → extração assíncrona`.
- **Exclusão lógica:** flag `active` + `@SQLRestriction` nas entidades JPA (20 entidades).
- **Mapeamento:** MapStruct (28 mappers, validados em compilação, sem reflection).
- **`shared/`:** segurança (`SecurityConfig`, `JwtAuthConverter`, `RateLimitingFilter`),
  handler global de exceções e utilitários.

### Módulos e rotas

Todas as rotas ficam sob `/api/v1`. Documentação interativa em `/swagger-ui.html`.

| Módulo | Responsabilidade | Rotas principais |
|---|---|---|
| `user` | Usuários, login/refresh/logout, recuperação de senha por código com TTL (Redis), e-mail | `/auth/*`, `/users/*` |
| `producer` | Produtores rurais; CPF/CNPJ gravado como hash HMAC-SHA256 (LGPD) | `/producers`, `/producers/search` |
| `farm` | Fazendas do produtor, com coordenada geográfica | `/farms`, `PATCH /farms/{id}/location` |
| `field` | Talhões da fazenda (área, cultura, tipo de solo) | `/fields` |
| `cycle` | Ciclos de cultivo por talhão (`ACTIVE` / `COMPLETED`) | `/fields/{id}/cycles`, `/cycles/{id}/finalize` |
| `operation` | Operações (plantio, pulverização, adubação, colheita, calagem, outra); reagendamento só de pendentes | `/operations`, `PATCH /operations/{id}/reschedule` |
| `visit` | Visitas técnicas com diagnóstico, itens praga/doença por severidade e fotos | `/fields/{id}/visits`, `/visits/{id}/photos` |
| `soilanalysis` | Upload do laudo PDF e extração automática em camadas | `/fields/{id}/soil-analyses`, `/soil-analyses/{id}/layers`, `/soil-analyses/{id}/extract` |
| `agrocalculator` | Calculadora agronômica e histórico de cálculos por talhão | `/agro-calculations/*`, `/fields/{id}/agro-calculations/*` |
| `reports` | Relatórios em PDF (`VISIT`, `MANAGEMENT`, `FULL_SEASON`), arquivados no servidor | `/reports/generate`, `/reports/{id}/pdf` |
| `agrilibrary` | Biblioteca de pragas, doenças e deficiências nutricionais por usuário | `/agricultural-libraries` |
| `weather` | Risco climático de uma operação na data e local da fazenda | `/weather/operation-risk` |
| `ai` | Assistente por chat com streaming SSE e *tool calling* | `POST /ai/stream` |
| `storage` | Object storage S3 (SeaweedFS, pelo SDK do MinIO) para fotos e laudos — sem controller; portas usadas por `visit`, `soilanalysis` e `reports` | — |

---

## 🤖 Assistente de IA

Sistema multiagente construído com **Spring AI 1.1.3 + Anthropic Claude**. A resposta é
transmitida por **Server-Sent Events** (`Flux<String>`, WebFlux).

```mermaid
flowchart TD
    A["POST /api/v1/ai/stream<br/>message + arquivo opcional"] --> B{"Tem arquivo?"}
    B -- sim --> C["OcrWorker<br/>lê PDF/imagem"]
    B -- não --> D["RouterWorker<br/>claude-haiku-4-5 · temp 0"]
    C --> D
    D --> E{"Categoria"}
    E -- PRODUCER --> F["ProducerWorker"]
    E -- FARM --> G["FarmWorker"]
    E -- FIELD --> H["FieldWorker"]
    E -- OPERATION --> I["OperationWorker"]
    E -- SOIL_ANALYSIS --> J["SoilAnalysisWorker"]
    E -- SIMPLE_AGRO --> K["SimpleAgroWorker<br/>+ RespondeAgro / AGROFIT"]
    F & G & H & I & J & K --> L["Tools determinísticas<br/>chamam os módulos de negócio"]
    L --> M["Resposta em streaming SSE"]
```

- **Estado do fluxo por usuário** (`FlowState`) em cache Caffeine: o roteador sabe se o usuário
  está no meio de um cadastro e mantém a categoria; pergunta de capacidade ou saudação sempre
  cai em `SIMPLE_AGRO`.
- **Tool calling:** cada worker expõe ferramentas determinísticas (`FarmTools`, `FieldTools`,
  `ProducerTools`, `OperationTools`, `SoilAnalysisTools`, `ReportTools`, `AgrofitTools`,
  `RespondeAgroApiTools`) que chamam as facades dos módulos — o modelo não grava nada direto.
- **Embrapa AgroAPI:** `RespondeAgro` (perguntas técnicas) e `AGROFIT` (defensivos
  registrados), com um único par de credenciais e token OAuth.
- **Memória de conversa:** janela de 20 mensagens (`MessageWindowChatMemory`).

---

## 🧪 Análise de solo e calculadora

### Extração do laudo (`soilanalysis`)

```mermaid
flowchart TD
    A["POST /fields/{id}/soil-analyses<br/>PDF"] --> B["Valida e grava no storage S3"]
    B --> C["Publica SoilAnalysisUploadedEvent"]
    C --> D["Listener assíncrono<br/>executor dedicado"]
    D --> E["PdfNormalizer<br/>descarta lixo antes de %PDF, remove proteção"]
    E --> F["claude-sonnet-4-6<br/>PDF nativo"]
    F -- falha --> G["PdfPageRenderer<br/>páginas a 150 DPI, até 20"]
    G --> F
    F --> H["ExtractedSoilReport<br/>uma camada por linha do laudo"]
    H --> I["CationConcentrationConverter<br/>mg/dm³ → cmolc/dm³"]
    I --> J{"Reconfere SB, CTC e V%<br/>com o laudo"}
    J -- diferença ≤ 5% --> K["OK"]
    J -- diferença > 5% --> L["DIVERGENT"]
    J -- faltam dados --> M["NOT_POSSIBLE"]
```

Estados do laudo: `PENDING → EXTRACTED | FAILED` (e `REVIEWED`, reservado). Reextração por
`POST /soil-analyses/{id}/extract`. O modelo usado fica gravado junto do resultado.

### Calculadora (`agrocalculator`)

Cada método vive no enum `AgronomicMethod` com **nome, fórmula, fonte bibliográfica e
premissas** — a resposta da API devolve a fórmula e o manual que sustentam o número.

| Endpoint | Método | Fórmula |
|---|---|---|
| `/soil-fertility-indices` | Índices do complexo sortivo | SB, t, T, V%, m% + classe de saturação por alumínio |
| `/cation-balance` | Balanço de cátions | Ca/Mg, Ca/K, Mg/K, (Ca+Mg)/K e participação de Ca, Mg e K na CTC (Lopes & Guilherme, 2004) |
| `/liming` | Calagem pela saturação por bases | `NC = T × (V2 − V1) / 100 × 100/PRNT` |
| `/liming-smp` | Calagem pelo índice SMP (RS/SC) | Tabela 6.2 do manual regional, corrigida por PRNT |
| `/gypsum` | Gesso pelo teor de argila | `50 × argila%` (anual) · `75 × argila%` (perene) |
| `GET /methods` | Catálogo | Lista os métodos com fórmula e fonte |

- `SoilRegion` deriva a região da UF da fazenda (`SUL`, `CERRADO`, `NAO_DEFINIDA`) e avisa o
  agrônomo quando o método escolhido não é o usual da região.
- As versões sob `/fields/{fieldId}/agro-calculations/*` gravam o cálculo no histórico do
  talhão; `GET /fields/{fieldId}/agro-calculations` lista e `DELETE /agro-calculations/{id}` remove.
- Os testes usam o exemplo numérico do próprio manual como oráculo.
- Backlog da expansão: [docs/plans/2026-09-17-backlog-calculadora-e-extracao-laudo.md](docs/plans/2026-09-17-backlog-calculadora-e-extracao-laudo.md).

---

## 🌦️ Clima

`GET /api/v1/weather/operation-risk?fieldId=&type=&date=` consulta a previsão do
**Open-Meteo** para a coordenada da fazenda e aplica as regras do tipo de operação
(`OperationWeatherRiskAnalyzer`). Timeouts curtos (3 s / 4 s): clima é acessório e não trava
o agendamento. `availability=NO_FORECAST` fora da janela de 16 dias e `UNAVAILABLE` quando a
consulta falha — nesses casos ausência de risco **não** significa operação segura.

> O plano gratuito do Open-Meteo é de uso não comercial. Para comercializar, contratar o plano
> pago ou trocar o adapter em `modules/weather/infrastructure/external`.

---

## 🔒 Segurança

- **Stateless:** JWT no header `Authorization`, validado como OAuth2 Resource Server contra o
  Keycloak (realm `safralogic-realm`, roles `AGRONOMO` e `DEV`). CSRF desabilitado por não
  haver sessão nem cookie.
- **Rotas públicas:** `/api/v1/auth/**`, `POST /api/v1/users` (cadastro inicial),
  `PUT /api/v1/users/{id}/set-password`, Swagger, `/actuator/health` e os downloads de
  fotos e laudos por chave de objeto.
- **Dono do recurso:** operações, talhões e relatórios só são lidos ou alterados pelo usuário
  que os criou.
- **Rate limiting (Bucket4j, por IP, por minuto):** 10 em `/auth` e `/users`, 15 em `/ai`,
  300 nas demais rotas.
- **LGPD:** CPF/CNPJ gravado como HMAC-SHA256 com *pepper* (`DOCUMENT_PEPPER`); trocar o pepper
  invalida os hashes existentes.
- **Segredos** só por variáveis de ambiente (`.env`, nunca versionado).

---

## 🚀 Stack

| Camada | Tecnologia |
|---|---|
| Linguagem / framework | Java 21 · Spring Boot 3.5.8 (Web, WebFlux, Data JPA, Security, Validation, Actuator, Mail, Thymeleaf, Retry) |
| IA | Spring AI 1.1.3 · Anthropic Claude (`claude-haiku-4-5` no roteador, `claude-sonnet-4-6` na leitura de laudos) |
| Identidade | Keycloak 26 (OAuth2 / OpenID Connect) + Keycloak Admin Client |
| Persistência | PostgreSQL (aplicação) · MySQL (Keycloak) · Redis (códigos de recuperação) · Caffeine (estado do chat) |
| Arquivos | SeaweedFS, S3 (fotos de visitas, laudos, relatórios) · Apache PDFBox 3.0.7 |
| Integrações | Embrapa AgroAPI (RespondeAgro, AGROFIT) · Open-Meteo |
| Qualidade | MapStruct · Lombok · SpringDoc OpenAPI 2.8 · Bucket4j · SonarCloud · JUnit 5 / H2 nos testes |
| Infra | Docker multi-stage (usuário não-root, healthcheck) · Docker Compose |

---

## 🛠️ Como executar

### Pré-requisitos
- Docker e Docker Compose
- Java 21 e Maven 3.9+ (só para rodar fora do Docker)
- Chave da API Anthropic e credenciais da AgroAPI Embrapa (obrigatórias: a aplicação não sobe sem `ANTHROPIC_API_KEY`)

### Passo a passo

1. **Clone o repositório**
   ```bash
   git clone https://github.com/CodeGuerrA/safralogic-backend.git
   ```

2. **Configure as variáveis de ambiente**
   ```bash
   cp .env.example .env
   ```
   Preencha as variáveis marcadas `[OBRIGATÓRIA]`. O `.env.example` cobre todas as variáveis
   lidas por `application.properties` e pelo `docker-compose.yml`, em 8 seções (portas,
   PostgreSQL, Keycloak, SMTP, Anthropic, AgroAPI, Redis, SeaweedFS, LGPD).

3. **Suba a stack completa**
   ```bash
   docker compose up -d
   ```

   | Serviço | Porta no host | Observação |
   |---|---|---|
   | `backend` | **8092** | API + Swagger (`http://localhost:8092/swagger-ui.html`) |
   | `postgres` | 5440 | banco principal |
   | `keycloak` | 8081 | console admin |
   | `keycloak-db` (MySQL) | 3310 | |
   | `redis` | 6382 | códigos de recuperação de senha |
   | `seaweedfs` | 9010 / 9011 | API S3 / painel (só em `127.0.0.1`) |

   As portas formam um bloco próprio para não colidir com outros projetos locais e são
   configuráveis pela seção 0 do `.env.example`.

4. **Keycloak — realm automático**
   O realm `safralogic-realm` (client `safralogic-client`, roles `AGRONOMO` e `DEV`) é importado
   de `keycloak/realm-export.json` no primeiro boot. Copie o *Client Secret* em
   `http://localhost:8081` → `safralogic-realm` → Clients → `safralogic-client` → Credentials
   para `KEYCLOAK_CLIENT_SECRET` no `.env` e reinicie o backend.

5. **Crie o primeiro usuário** (rota pública)
   ```bash
   curl -X POST http://localhost:8092/api/v1/users \
     -H "Content-Type: application/json" \
     -d '{"firstName":"Joao","lastName":"Silva","email":"joao@exemplo.com"}'
   ```
   A senha temporária vai por e-mail. Sem SMTP, defina a senha no console do Keycloak
   (Users → Credentials) e atribua a role `AGRONOMO`.

6. **Alternativa — backend fora do Docker**
   ```bash
   docker compose up -d postgres keycloak keycloak-db redis seaweedfs seaweedfs-init
   ./mvnw spring-boot:run
   ```
   Nesse modo a API sobe em **8082** e as variáveis do `.env` precisam estar exportadas no shell.

### Banco já existente

O schema é mantido por `spring.jpa.hibernate.ddl-auto=update`. Bancos criados antes de
18/09/2026 carregam uma `CHECK` antiga na coluna `soil_calculations.method` que o `update`
não remove; rode uma vez:

```sql
ALTER TABLE soil_calculations DROP CONSTRAINT soil_calculations_method_check;
```

### Testes

```bash
./mvnw clean test
```

90 classes de teste (unitários de domínio, serviços com mocks, controllers com
`MockMvc`, adapters com H2). Última execução: 316 testes, 0 falhas.

---

## 📋 Aderência ao TCC

Requisitos funcionais RF01–RF17 do TCC e onde estão no código:

| RF | Requisito | Implementação |
|---|---|---|
| RF01 | Cadastro e autenticação | `AuthController`, `UserController`, Keycloak, `RedisPasswordRecoveryCodeAdapter` |
| RF02–RF04 | Produtores, fazendas, talhões | `ProducerController`, `FarmController`, `FieldController` |
| RF05 | Ciclos de cultivo | `CycleController` |
| RF06 | Operações e reagendamento | `OperationController`, regra em `Operation` |
| RF07 | Visitas técnicas | `VisitController`, `VisitDiagnosticItem`, `SeverityLevel` |
| RF08 | Upload e storage | `MinioStorageAdapter` via `StorageUploadPort` |
| RF09 | Análise de solo | `SoilAnalysisController`, `ExtractSoilAnalysisService`, `SpringAiSoilReportExtractionAdapter` |
| RF10 | Assistente de IA | `AiController` (SSE), workers e tools |
| RF11 | Relatórios PDF | `ReportController`, `ReportType` |
| RF12 | Biblioteca agrícola | `AgriculturalLibraryController` |
| RF13 | APIs da Embrapa | `AgrofitWorker`, `RespondeAgroWorker` |
| RF14 | Previsão de chuva | `WeatherController`, `OpenMeteoForecastAdapter` |
| RF15 | Calculadora agronômica | `AgroCalculationController`, `SoilCalculationHistoryController` |
| RF16 | Geolocalização da fazenda | `PATCH /farms/{id}/location`, `Coordinates` |
| RF17 | Calagem SMP e aviso de região | `SmpLimingCalculator`, `SoilRegion` |

Planos e decisões de projeto ficam em [`docs/plans/`](docs/plans/) e
[`docs/superpowers/plans/`](docs/superpowers/plans/).

---

## 📝 Padrões de desenvolvimento

- **Identificadores em inglês**; mensagens, rótulos e textos para o agrônomo em português.
- **Domínio sem framework:** nenhuma anotação Spring/JPA em `domain/`; adapters implementam as portas.
- **Injeção por construtor** com `@RequiredArgsConstructor`.
- **Nomenclatura de contratos:** `*Request` / `*Response` (o módulo `reports` ainda mantém `*DTO` legado).
- **Números:** `BigDecimal` a partir de `String`; `divide`/`setScale` sempre com escala e `RoundingMode`.
- **Fórmulas:** toda fórmula nova entra em `AgronomicMethod` com nome, fórmula, fonte e premissas; sem fonte, não entra.
- **Testes:** proporcionais à mudança; para cálculo, o oráculo é o exemplo do manual, não um valor gerado pela implementação.
- **Exceções:** todas herdam diretamente de `BusinessException` e viram HTTP no handler global.
- **Logs sem PII.**
