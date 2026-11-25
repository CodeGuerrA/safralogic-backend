# Migração para Spring Boot 4 + Spring Framework 7 + Spring AI 2.x (levantamento e plano)

- **Data:** 25/11/2026
- **Estado:** só levantamento. Nenhum código nem o `pom.xml` foram alterados.
- **Objetivo:** chegar à session memory do Spring AI (núcleo na 2.1), que substitui `ChatMemory` e `MessageChatMemoryAdvisor` (depreciados para remoção na 3.0).

Cada ponto traz o **fato** (arquivo e linha, ou o comando rodado) e a **fonte** da regra. O que é estimativa está marcado como estimativa: não medi tempo de trabalho.

> **Correção de 25/11/2026, mesma data:** a primeira versão deste plano dizia que a 2.1 não tinha GA. Estava errado.
>
> - O [Spring AI 2.1.0 GA saiu em 20/11/2026](https://spring.io/blog/2026/11/20/spring-ai-2-1-0-GA-available-now/), junto com a 2.0.3. Os artefatos estão no Maven Central desde 19/11 (cabeçalho `last-modified` do `spring-ai-bom-2.1.0.pom`).
> - O anúncio diz que a 2.1 "is built on Spring Boot 4.2", e as notas de atualização dizem que a 2.0 roda no Boot 4.1.
> - A 2.1.0 e a 2.0.3 corrigem 13 CVEs.
> - Na documentação da 2.1, a session memory continua só de acréscimo. O filtro de eventos atua só na leitura: o evento excluído "stays in the log".
>
> A ordem passa a ser esta, com uma mudança de comportamento por vez:
>
> 1. **Etapa 1:** Boot 4.1.3 + Spring AI 2.0.3. A temperatura continua valendo, então o comportamento do assistente não muda.
> 2. **Etapa 1b:** Boot 4.2.0 + Spring AI 2.1.0. Aqui entram a temperatura descartada, o SDK Anthropic 3.8 e as opções do prompt sem mescla com os padrões do modelo. A suíte `llm` mede o efeito.
> 3. **Etapa 4:** a session memory, com o spike do `RefusalHandback` antes.
>
> O texto abaixo segue como foi escrito. Onde ele disser "2.1 em RC", vale esta correção.

---

## 1. Resposta curta

1. **A ordem é obrigatória:** Spring AI 2.0.x exige Boot 4.0.x/4.1.x, e o Boot 4 manda subir antes para o último 3.5.x. Não existe atalho só para a session memory.
2. **Migrar Boot 4 + Spring AI 2.0.x pode começar já.** É a parte grande, estável e independente da sessão.
3. **A session memory deve esperar a 2.1 GA.** Em 25/11/2026 a 2.1 está em RC, e a própria documentação da 2.1 diz que a session memory ainda não é estável. Além disso, o nosso `RefusalHandback` apaga uma troca da memória, e a sessão só aceita acréscimos: isso pede um spike antes.
4. **Os maiores riscos não são de compilação, são silenciosos:** o `ChatJacksonConfig` deixa de valer no Jackson 3 (anexo grande recusado), a `temperature(0.0)` passa a ser descartada na 2.1, e o `ddl-auto=update` roda sob o Hibernate 7.2.

---

## 2. Versões e fontes

| Item | Hoje | Alvo | Fato | Fonte |
|---|---|---|---|---|
| Spring Boot | 3.5.8 | 3.5.x mais recente → 4.0.x/4.1.x | `pom.xml:8` | [Guia de migração do Boot 4.0, "Upgrade to the Latest 3.5.x Version"](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide) |
| Spring AI | 1.1.3 | 1.1.8 → 2.0.x → 2.1 GA | `pom.xml:31` | [Spring AI 1.1.8](https://spring.io/blog/2026/06/12/spring-ai-1-1-8-1-0-9-avaialble-now/); [2.0.0 GA, 12/06/2026](https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now/); Context7 `/spring-projects/spring-ai`, getting-started: "Spring AI 2.0.x supports Spring Boot 4.0.x and 4.1.x" |
| Spring AI 2.1 | — | RC | RC1 em 23/10/2026; RC2 só citado por fonte secundária; sem GA anunciada até 25/11 | [2.1.0-M1](https://spring.io/blog/2026/09/25/spring-ai-2-1-0-M1-available-now/); [notícia do RC1](https://letsdatascience.com/news/spring-ai-210-rc1-adds-session-memory-and-tool-confirmation-253f5890); [docs 2.1, session](https://docs.spring.io/spring-ai/reference/2.1/api/session.html) ("still in development") |
| Java | 21 | 21 (o Boot 4 pede 17+) | `pom.xml:30`; `java -version` → 21.0.11 | Guia do Boot 4, "Review System Requirements" |
| Hibernate | 6.x | 7.2 | `application.properties:10` `ddl-auto=${JPA_DDL_AUTO:update}` | [Release notes do Boot 4.0, "Dependency Upgrades"](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Release-Notes) |
| Jackson | 2 | 3 (`tools.jackson`) | 45 arquivos de produção importam `com.fasterxml.jackson` | [Blog Spring, Jackson 3](https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring) |
| Testcontainers | 1.21.4 | 2.0 | `pom.xml:37`; 6 testes | Release notes do Boot 4.0; [receita OpenRewrite](https://docs.openrewrite.org/recipes/java/spring/boot4/upgradespringboot_4_0-community-edition) |
| springdoc | 2.8.16 | 3.0.x | `pom.xml:152` | [README do springdoc](https://github.com/springdoc/springdoc-openapi): "For Spring-boot v4 support, make sure you use springdoc-openapi v3" |
| Flyway | — | — | **O projeto não usa Flyway** (nenhuma ocorrência no `pom.xml` nem no `application.properties`; o schema sai do `ddl-auto`) | comando `grep -n flyway pom.xml src/main/resources/application.properties` sem resultado |

---

## 3. O que muda e onde bate no SafraLogic

### 3.1 Build e starters (Boot 4)

| Mudança | Onde bate | Fonte |
|---|---|---|
| Starters modulares; `spring-boot-starter-web` → `-webmvc`; `-oauth2-resource-server` → `-security-oauth2-resource-server`. Os nomes antigos ficam depreciados. Há `spring-boot-starter-classic` e `-test-classic` como ponte | `pom.xml` (starters de web, webflux, security, oauth2, data-redis, mail, thymeleaf, test) | Guia do Boot 4, "Module Dependencies > Starters", "Deprecated Starters", "Classic Starters" |
| **Gestão de versão do spring-retry removida**: exige versão explícita; o guia sugere migrar para `org.springframework.core.retry` | `EmailRetryConfig.java:18` (`@EnableRetry`), `EmailSenderService.java:56,91` (`@Retryable`, `@Recover`), `ReportAsyncConfig.java:38` e `ReportGenerationJob.java:36` (`RetryTemplate`) | Guia do Boot 4, "Dependency Management for Spring Retry" |
| `spring-boot-properties-migrator` aponta e migra as propriedades renomeadas em tempo de execução | `application.properties` (Jackson, Redis, actuator, Tomcat) | Guia do Boot 4, "Configuration Properties Migration" |
| `spring-boot-starter-web` não traz mais `RestTemplate` | `KeycloakRestTemplateConfig`, `KeycloakHttpExecutor` (módulo `user`) | Guia do Boot 4 (busca web: "spring-boot-starter-web doesn't include RestTemplate anymore") |

### 3.2 Jackson 3

- **Fato:** 45 arquivos de produção importam Jackson; **31 arquivos (produção + teste) usam só anotações**, e essas **não mudam**: "except for jackson-annotations which remains unchanged" ([blog Spring](https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring)).
- **O que muda de verdade** (imports de `databind`/`core`/`datatype`), por módulo, medido com `grep -rlE "import com\.fasterxml\.jackson\.(databind|core|datatype)"`:

| Módulo | Produção | Teste |
|---|---|---|
| ai | 3 | 3 |
| soilanalysis | 4 | 3 |
| zarc | 2 | 1 |
| agrocalculator, operation, reports, user, visit | 1 cada | 3, 2, 3, 1, 2 |
| shared | 0 | 1 |

- **Pontos que pedem cuidado:**
  1. **Risco silencioso:** `modules/ai/api/config/ChatJacksonConfig.java:3,21` usa `Jackson2ObjectMapperBuilderCustomizer` para subir o `StreamReadConstraints.maxStringLength` dos anexos do chat. No Boot 4 o conversor HTTP é Jackson 3; esse customizador não chega nele, e o anexo grande volta a ser recusado sem erro de compilação. Troca: `JsonMapperBuilderCustomizer` (exemplo no blog do Spring). Precisa de teste que envie um anexo acima de 20 MB de texto.
  2. `operation/api/dto/request/CostValue.java:9,24` estende `StdDeserializer` (muda de pacote e de assinatura).
  3. `ObjectMapper` estáticos: `UnverifiedTokenClaims.java:27`, `VisitPhotoListCodec.java:17`, `SaveSoilCalculationService.java:67`, `ToolCallEventBus.java:33`.
  4. Propriedades: `application.properties:22-26` (`write-dates-as-timestamps`, `default-property-inclusion`, `use-big-decimal-for-floats`). A última é crítica: o comentário na linha 24 diz que sem ela o teor decimal do laudo chega corrompido. Conferir com o properties-migrator e com o teste de extração.
- **Estratégia:** o blog do Spring permite Jackson 2 e 3 juntos e indica migrar para o 3 primeiro, com `spring.jackson.use-jackson2-defaults` como segunda opção. Como o Spring AI 2.0 já usa Jackson 3 por dentro (`ModelOptionsUtils.JSON_MAPPER` virou `JacksonUtils.getDefaultJsonMapper()`, Context7, upgrade-notes "JSON Utilities Refactoring"), o código da aplicação pode migrar módulo por módulo, mas o `ChatJacksonConfig` vai no mesmo passo do Boot 4.

### 3.3 Spring Security 7

- **Fato:** `shared/config/security/SecurityConfig.java:65-89` já usa a DSL com lambda, `requestMatchers` com String e `oauth2ResourceServer(... jwt(...))`; 4 arquivos com `@PreAuthorize`.
- **Fonte:** [Security 7, migração web](https://docs.spring.io/spring-security/reference/migration-7/web.html): `AntPathRequestMatcher` e `MvcRequestMatcher` saem e tudo vira `PathPatternRequestMatcher`, com padrões mais estritos.
- **Leitura:** `"/api/v1/users/*/set-password"` (linha 80) é válido no `PathPattern`. Risco baixo, mas o smoke de segurança tem de rodar: rota protegida sem token **dá 401** e login real seguido de chamada autenticada dá 200 (nota `~/ClaudeBrain/principios/safe-delivery.md`, item 10).

### 3.4 Banco (Hibernate 7.2) e Flyway

- **Fato:** sem Flyway; `ddl-auto=update` (`application.properties:10`).
- **Risco:** o Hibernate 7 pode gerar DDL diferente no `update`. A memória do projeto já registra um caso igual: o CHECK de enum em `soil_calculations`, `soil_analysis_layers` e `alerts`, que recusou valor novo.
- **Regra:** banco tem de ser compatível com a versão anterior para a reversão funcionar (nota `principios/safe-delivery.md`, item 3, e `[[schema-migrations]]`).
- **Ação:** antes de qualquer ambiente, subir a versão nova contra uma **cópia** do banco e comparar o schema (`pg_dump --schema-only` antes e depois). A execução passa pelo `gate-banco` (pg-aiguide + tríade).

### 3.5 Testes

| Mudança | Fato | Fonte |
|---|---|---|
| `@MockBean`/`@SpyBean` removidos → `@MockitoBean`/`@MockitoSpyBean` | **8 arquivos** ainda usam (operation 3, visit 2, inventory 3); 42 já usam `@MockitoBean` | Guia do Boot 4, "@MockBean and @SpyBean Removal" (lido pelo resumo da página, não pelo texto literal) |
| Starters de teste por tecnologia (`-webmvc-test`, `-data-redis-test`…) | 113 testes com `@SpringBootTest`/`@WebMvcTest`/`@DataJpaTest`, de 530 arquivos de teste | Guia do Boot 4, "Test Code" |
| Testcontainers 2: artefatos com prefixo `testcontainers-` | 6 testes com `PostgreSQLContainer` | Busca web + receita OpenRewrite |
| Jackson 3 nos testes | 19 arquivos de teste com `databind`/`core`/`datatype`; `CalculatorHarness` usa `Jackson2ObjectMapperBuilder` | Blog do Spring sobre o Jackson 3 |
| `AnthropicApi` removido na 2.0 | Só em teste: `SoilReportExtractionAccuracyTest.java:23,104` (grupo `llm`, fora do build padrão) | Context7, anthropic-migration: "AnthropicApi and its nested DTOs: Removed" |

### 3.6 Spring AI 1.1 → 2.0 → 2.1 (módulo `ai`)

**Fato de escala:** 101 arquivos Java no módulo `ai`; 42 arquivos de produção importam `org.springframework.ai` (40 em `ai`, 2 em `soilanalysis`); 34 arquivos de teste.

| Mudança | Versão | Onde bate | Fonte (Context7 `/spring-projects/spring-ai`, upgrade-notes) |
|---|---|---|---|
| `defaultOptions()`/`options()` do `ChatClient` passam a aceitar o **builder**, não o objeto pronto. Não compila | 2.0 | `AiConfig.java:91,156,166,234,249,264,279,325` (todos com `.build()`) | "ChatClient Options Now Require a Builder" |
| `ModelOptionsUtils` perde os métodos JSON | 2.0 | Sem uso direto (grep sem resultado) | "JSON Utilities Refactoring" |
| `AnthropicApi` e o construtor do `AnthropicChatModel` saem; `maxTokens` padrão vai de 500 para 4096 | 2.0 | Só no teste `llm` citado acima; os beans já definem `maxTokens` | anthropic-migration, "What Changed" |
| `DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER` muda; a memória fica **fora** do laço de ferramentas e grava só a troca final | 2.x | Os 4 agentes com `MessageChatMemoryAdvisor` (`AiConfig.java:240,255,270,285`) | "Changed: Advisor.DEFAULT_CHAT_MEMORY_PRECEDENCE_ORDER" |
| **SDK Anthropic 3.x: `temperature`, `topP` e `topK` são descartados com WARN** | 2.1 | `AiConfig.java:94,236,252,267,281,327` e `application.properties:178` (`temperature=0.0`) | "Changed: Anthropic Java SDK 3.x" |
| Chave de API em `Authorization: Bearer` no lugar de `X-Api-Key` | 2.1 | Sem proxy nosso no meio; baixo risco | idem |
| `ChatMemory`, `MessageWindowChatMemory`, `ChatMemoryRepository` e `MessageChatMemoryAdvisor` depreciados para remoção na 3.0 | 2.1 | ver 3.7 | "Deprecations > Chat Memory" |

O descarte da temperatura muda o comportamento: hoje o roteador (`routerAgent`, linha 89) e os especialistas rodam com `temperature(0.0)` para responder de forma estável. Na 2.1 isso deixa de valer. A suíte `llm` (`-Dgroups=llm`) precisa rodar antes e depois para medir a diferença na classificação do roteador.

### 3.7 Session memory: o que muda na nossa memória

**Hoje** (fatos):
- `CaffeineChatMemoryRepository.java:35-39`: expira após 30 min sem uso, teto de 5.000 conversas, memória por instância.
- `AiConfig.java:81-86`: `MessageWindowChatMemory` com `maxMessages(20)`.
- 10 workers passam `ChatMemory.CONVERSATION_ID` (ex.: `OperationWorker.java:187`, `AgrofitWorker.java:61` com prefixo `AGROFIT_`).
- `RefusalHandback.java:52` chama `forgetLastExchangeAnsweredWith`, que **apaga** a última troca recusada (`SpringAiConversationMemoryAdapter.java:26-39`), para o próximo especialista não aprender que aquele pedido "não se faz aqui".

**Na session memory** (Context7, `api/session/*` e `api/chat-memory.adoc`, "Migrating to Session Memory"):

| Hoje | Session memory | Impacto |
|---|---|---|
| `MessageChatMemoryAdvisor.builder(chatMemory)` | `SessionAdvisors.builder(sessionService)` (artefato `spring-ai-session-advisor`) | 4 beans no `AiConfig` |
| `ChatMemory.CONVERSATION_ID` | `MemoryAdvisor.CONVERSATION_ID` (**mesma chave**) ou `SessionAdvisors.session(id)` | Os 10 workers mudam só o import |
| `maxMessages(20)` | janela no advisor (`EventFilter.lastN`) ou compactação (`WindowCompactionStrategy`) | Decidir entre janela e resumo |
| `CaffeineChatMemoryRepository` (30 min, teto de 5.000) | `InMemorySessionRepository` ou `JdbcSessionRepository` (PostgreSQL) | Ver os dois problemas abaixo |
| Apagar a troca recusada | **Não existe**: "Existing events never move, change or disappear" (jdbc.adoc, "Implementing a repository") | **Bloqueio de desenho** |

**Dois problemas a resolver:**

1. **Apagar a troca recusada.** O log de sessão é só de acréscimo. Saídas possíveis, todas **a provar num spike**:
   - (a) não deixar a troca recusada entrar no log, cortando a gravação no `SessionTurnAdvisor` quando a resposta traz a marca;
   - (b) uma compactação própria que cubra a troca recusada;
   - (c) um filtro de evento que esconda a resposta com a marca.

   Não confirmei na documentação que (a) ou (c) sejam possíveis: o `EventFilter` mostrado filtra por tipo de mensagem e janela, não por conteúdo.
2. **Prazo e teto.** O TTL padrão é 60 dias, e as sessões expiradas **não são varridas sozinhas**: o `deleteExpiredSessions` tem de rodar num agendador (concepts.adoc, `SessionService`). O `InMemorySessionRepository` não mostra teto de tamanho na documentação lida. Sem os dois, perdemos as garantias de hoje (30 min e 5.000). Opções:
   - InMemory com TTL de 30 min e `@Scheduled` chamando `deleteExpiredSessions`;
   - `JdbcSessionRepository` no Postgres, que sobrevive a reinício e serve a mais de uma instância, mas cria tabela nova. Isso é decisão de banco à parte, num projeto sem Flyway.

**Segurança (IDOR):** o id da conversa sai do usuário autenticado no servidor (`advisor.param(ChatMemory.CONVERSATION_ID, userId)`), nunca da requisição. A migração tem de manter isso: o id da sessão nunca vem do corpo da chamada (regra do hook de segurança: autorização por objeto, OWASP A01).

---

## 4. Esforço e risco por módulo

Os números de arquivos foram **medidos** (comandos acima). Os dias são **estimativa**, não medida: uma pessoa, contando código, testes e verificação local.

| # | Módulo / área | O que muda | Arquivos afetados (medido) | Esforço (estimativa) | Risco | Por quê |
|---|---|---|---|---|---|---|
| 1 | Build (`pom.xml`) | Starters, springdoc 3, Testcontainers 2, spring-retry com versão, properties-migrator | 1 | 0,5–1 dia | Médio | Muitas peças de uma vez; o classic segura o resto |
| 2 | `shared` | Security 7, `EmailRetryConfig`, Jackson | 3 de produção + 1 de teste | 0,5–1 dia | Médio | Autenticação é caminho crítico; smoke 401/200 obrigatório |
| 3 | Testes (transversal) | `@MockBean` → `@MockitoBean`, starters de teste, Testcontainers 2 | 8 + 6 + starters | 1 dia | Baixo | Troca mecânica; OpenRewrite cobre parte |
| 4 | `user` | Keycloak (`RestTemplate`, admin client com Jackson 2), Jackson | 1 de produção + 1 de teste; ~13 do Keycloak para conferir | 1 dia | Médio | O admin client 26.0.7 depende de Jackson 2 e da API JAX-RS: precisa conferir no classpath novo |
| 5 | `reports` | `RetryTemplate` (spring-retry), Jackson | 2 + 1 de produção, 3 de teste | 0,5 dia | Baixo | — |
| 6 | Banco (todos os módulos JPA) | Hibernate 7.2 com `ddl-auto=update` | — | 1 dia | **Alto** | DDL silenciosa; precedente do CHECK de enum |
| 7 | `soilanalysis`, `agrocalculator`, `zarc`, `operation`, `visit` | Jackson 3 (databind), `StdDeserializer`, `use-big-decimal-for-floats` | 9 de produção, 11 de teste | 1,5–2 dias | Médio-alto | O teor decimal do laudo depende do Jackson |
| 8 | `ai`, passo 2.0 | `defaultOptions` com builder, `ChatJacksonConfig`, ordem do advisor, teste `llm` | `AiConfig` + 3 de produção com Jackson + 1 de teste | 1–1,5 dia | **Alto** | Anexo grande recusado em silêncio; memória fora do laço de ferramentas |
| 9 | `ai`, passo 2.1 (session) | `SessionAdvisors`, prazo e teto, `RefusalHandback`, temperatura descartada | `AiConfig`, 2 arquivos de memória, 10 workers, `RefusalHandback` e os testes | 2–3 dias + spike de 1 dia | **Alto** | Desenho do "esquecer" e comportamento sem temperatura |
| 10 | `ndvi`, `weather`, `alert`, `cycle`, `farm`, `field`, `inventory`, `producer`, `storage`, `sync`, `agrilibrary` | Só anotações do Jackson ou nada; o `WebClient` de `ndvi` e `weather` continua | 0 de produção com databind | ≤0,5 dia (compilar e rodar a suíte) | Baixo | Anotações não mudam |

**Total estimado:** 9 a 12 dias até o Spring AI 2.0 em ambiente local (passos 1 a 8), mais 3 a 4 dias para a session memory depois da 2.1 GA. Estimativa, não medida.

---

## 5. Ordem proposta

Cada etapa numa branch própria, com a suíte verde antes da próxima. **Nada vai a homologação nem a produção sem o Carlos pedir** (regra inviolável do CLAUDE.md global).

1. **Etapa 0, ainda no 3.5:**
   - Boot 3.5.x mais recente e Spring AI 1.1.8;
   - trocar os 8 `@MockBean`;
   - rodar a suíte inteira e a suíte `llm` para ter a **linha de base** (as respostas do roteador e a extração de laudo).

   Fonte: guia do Boot 4, "Before You Start".
2. **Etapa 1, Boot 4 + Spring AI 2.0.x juntos** (não há Spring AI 1.x para Boot 4):
   - starters classic;
   - springdoc 3, Testcontainers 2, spring-retry com versão explícita;
   - properties-migrator;
   - `ChatJacksonConfig` → `JsonMapperBuilderCustomizer`;
   - `defaultOptions` com builder;
   - **código da aplicação ainda em Jackson 2 onde compilar** (coexistência documentada).
3. **Etapa 2, banco:** comparar o schema do Hibernate 7.2 numa cópia do banco antes de qualquer ambiente (feita, seção 9).
4. **Etapa 3, Jackson 3 por módulo:** `shared` → `user` → `reports` → `operation`/`visit` → `agrocalculator`/`soilanalysis`/`zarc` → `ai`. Depois, tirar os starters classic (o properties-migrator já saiu na etapa 1, seção 8).
5. **Etapa 4, depois da 2.1 GA:**
   - spike do `RefusalHandback` sobre a sessão;
   - escolher InMemory com agendador ou JDBC (decisão de banco à parte);
   - migrar os 4 agentes com memória e os 10 workers;
   - rodar a suíte `llm` contra a linha de base, por causa da temperatura descartada.

---

## 6. Vale esperar a 2.1 GA?

**Para a session memory, sim. Para o Boot 4, não.**

1. **Evidência de instabilidade:** a documentação da 2.1 diz que a session memory "is still in development and not considered stable" e aponta a 2.0.2 como a última estável ([docs 2.1, session](https://docs.spring.io/spring-ai/reference/2.1/api/session.html), resumo da busca). A notícia do RC1 diz que a equipe esperava retorno sobre a session memory antes da GA.
2. **Sem pressa de remoção:** `ChatMemory` só sai na **3.0**. Na 2.0 e na 2.1 ele continua funcionando, só depreciado (upgrade-notes, "Deprecations > Chat Memory").
3. **Nosso bloqueio é de desenho, não de versão:** apagar a troca recusada não tem equivalente direto. O spike precisa da API final, e ela pode mudar entre o RC e a GA (o M1 já mudou o `appendEvent`, segundo o blog do 2.1.0-M1).
4. **O Boot 4 tem valor sozinho e tira o risco grande do caminho:** quando a 2.1 sair, sobra só a troca da memória.

**Sinal para começar a Etapa 4:** o post "Spring AI 2.1.0 GA Available Now" no spring.io e o artefato `spring-ai-session-advisor` 2.1.0 no Maven Central.

---

## 7. O que não foi verificado

- Não rodei build nem testes; todo impacto vem de leitura do código e das notas oficiais.
- O guia do Boot 4 foi lido em parte literal e em parte pelo resumo da página (a página é maior que o limite de leitura). A remoção do `@MockBean` veio do resumo.
- Não confirmei se o `EventFilter` filtra por conteúdo, nem se o TTL da sessão conta da criação ou do último uso.
- Não confirmei a compatibilidade do `keycloak-admin-client` 26.0.7 com o Jakarta EE 11 do Boot 4.
- Os dias são estimativa.

## 8. O que a Etapa 1 encontrou na prática (25/11/2026)

Achados que o levantamento não previu, cada um com a fonte da decisão:

1. **CHECK em enum com conversor (Hibernate 7.0).** O Hibernate passou a gerar `CHECK (... IN (...))` também para enum gravado por `AttributeConverter`, e não há opção para desligar ("What's new" do 7.0, "Converted Enums and Check Constraints"). Com `ddl-auto=update`, cada valor novo do enum quebraria o insert. Decisão: o dialeto `ConvertedEnumWithoutCheckPostgreSQLDialect` (e o equivalente H2 nos testes) devolve `null` em `getCheckCondition`. Sai na Etapa 2, com a migração versionada.
2. **Junção com o pai restrito.** Num caminho `filho.pai.id`, o Hibernate 7 não confia mais na chave estrangeira quando o pai tem `@SQLRestriction`: faz a junção e aplica o filtro. Ao carregar, a associação com pai escondido vira `null` (guia de associações, seção do `@NotFound`; teste `RestrictedToOneTest` do hibernate-orm). Na cascata de exclusão, os filhos de um pai já desativado sumiam. Decisão: coluna somente leitura da chave estrangeira (`fieldId`, `farmId`, `producerId`) nas consultas de cascata e no mapeamento para o domínio. As consultas pelo dono continuam com a junção, porque nelas o pai desativado deve sumir.
3. **Erros do Spring AI 2.0.** Os erros passam a vir do SDK oficial (`com.anthropic.errors.*`) e do Jackson 3 (`tools.jackson.core.JacksonException`). O adaptador do laudo e o advisor de validação foram ajustados.
4. **Starters de teste por tecnologia.** O `spring-boot-starter-test-classic` trazia auto-configurações de Gson e JSON-B sem as bibliotecas, e o `@JsonTest` não subia. Ele foi trocado por `webmvc-test`, `data-jpa-test` e `security-test`.
5. **Padrões do Jackson 3.** O `FAIL_ON_NULL_FOR_PRIMITIVES` passou a valer `true` (databind #4858). Com o DTO criado pelo construtor, campo ausente vira nulo (#5734), e um corpo sem `useAi` dava 400 no `/reports/generate`. O mantenedor diz que não existe lista completa das mudanças de padrão. Decisão: `spring.jackson.use-jackson2-defaults=true`, que chama `configureForJackson2()` e mantém o contrato HTTP do app e do web (how-to do Spring MVC, "Customize the Jackson JsonMapper"), mais a linha explícita do campo nulo. A revisão flag por flag fica para a etapa 3. Observação: o `application.properties` de teste esconde o de produção, então a regra precisa estar nos dois.
6. **Data em SQL nativo.** O Hibernate 7 devolve `LocalDateTime` onde o 6 devolvia `java.sql.Timestamp` (observado no log, sem documentação encontrada). O feed de sincronização dava 500 com `ClassCastException`. O `NativeSyncChangeFeedAdapter` passou a aceitar os dois tipos.
7. **Anotação do Jackson 2 ignorada (achado da revisão de segurança).** O Jackson 3 só lê as anotações de `tools.jackson.databind.annotation`. O `@JsonDeserialize` de `com.fasterxml` no `CostValue` era ignorado: o PUT de operação com custo dava 400, e o `null` não limpava mais o custo. O teste do custo não pegou porque lia o JSON com o `ObjectMapper` do Jackson 2. Decisão: desserializador e anotação do Jackson 3, e o teste passa a ler com `JsonMapper.builder().configureForJackson2()`, o mesmo comportamento do corpo HTTP. Era o único uso de anotação do `databind` no código principal (`git grep`). As anotações de `com.fasterxml.jackson.annotation` (`@JsonProperty` e outras) continuam valendo nos dois.
8. **Migrador de propriedades fora do jar.** O `spring-boot-properties-migrator` só acusou as três chaves `spring.jackson2.*` da ponte, que estão depreciadas, ainda valem e são de propósito. Ele saiu do `pom.xml` para não entrar no jar de produção.
9. **OpenRewrite não rodou:** a execução do plugin foi negada pela permissão do ambiente, e a migração foi feita à mão. Para usar o plugin, é preciso uma regra de permissão para `./mvnw rewrite:*`.

## 9. O que a Etapa 2 encontrou na prática (25/11/2026)

Método: uma cópia do banco local (`pg_dump` para `safralogic_etapa2`) recebeu o `ddl-auto=update` do Hibernate 7.4 com o SQL no log, e um banco vazio (`safralogic_etapa2_vazio`) recebeu o `ddl-auto=create`. Os dois foram comparados ao banco atual por `pg_dump --schema-only`.

1. **Update na cópia: um único DDL, inútil e com trava.** O `ddl-auto=update` só emitiu `ALTER TABLE zarc_planting_windows ALTER COLUMN uf|risks SET DATA TYPE char(n)` e o repetia a cada subida. Com `columnDefinition = "char(n)"` num `String`, o Hibernate compara o `VARCHAR` do tipo Java com o `bpchar` do banco (`ColumnDefinitions.hasMatchingType`). Medido: sem reescrita (`relfilenode` 16980 antes e depois), índices iguais, 1.036.214 linhas, mas com trava exclusiva na tabela. Pôr só `length` não resolveu. Decisão: `@JdbcTypeCode(SqlTypes.CHAR)` com `length`, que declara o mesmo tipo. Depois da troca, 0 DDL, e o schema da cópia ficou idêntico ao de antes.
2. **Banco novo: chave estrangeira anulável.** As colunas somente leitura da Etapa 1 (`field_id`, `farm_id`, `producer_id`) não diziam `nullable = false`, e no `create` a chave estrangeira saía anulável. Decisão: `nullable = false` nas quatro. Com isso, as colunas do banco novo batem com as do atual.
3. **O que o banco atual tem e o Hibernate não cria** (já existia antes da migração, veio dos scripts manuais em `docs/sql`): 14 índices (os do feed de sincronização, `alerts(operation_id)` e outros), `UNIQUE producers(user_id, document)` e `(user_id, email)`, e o CHECK antigo de `alerts.severity`. Um ambiente novo criado só pelo Hibernate ficaria sem eles. É o argumento para a migração versionada (Flyway com linha de base e um schema por módulo), que é decisão de arquitetura e fica para aprovação à parte. Até lá, o dialeto sem CHECK da seção 8, item 1, continua.
4. **Mudanças de DDL do Hibernate 7.3/7.4** (`@Version` e `@CreationTimestamp`/`@UpdateTimestamp` com `NOT NULL`, `UNIQUE` em `@ElementCollection` de `Set`): o `update` não as aplica a tabelas que já existem, e não apareceram na cópia.
5. **Testes de Postgres real.** `SyncFeedPostgresTest` (14) e `CycleOneActivePerFieldPostgresTest` (1) só rodam com `SYNC_PG_URL`, `SYNC_PG_USER` e `SYNC_PG_PASSWORD`. Rodados contra o banco criado pelo Hibernate 7: 15 de 15. Os outros 4 ignorados da suíte são do grupo `external`.
6. **Instabilidade:** numa das rodadas da suíte, o `UploadLimitOverRealTomcatTest` (Tomcat numa porta real) deu "Broken pipe" nos 4 testes. Sozinho, passou 3 de 3, e não depende das entidades mexidas. Fica registrado como teste sensível a carga.

Não verificado: se o Hibernate 6 também emitia o ALTER do ZARC (os logs do Boot 3.5 não têm SQL).

## 10. Fase 1 do Flyway (25/11/2026)

Decisão aprovada pelo Carlos ("Sim, aplicar Fase 1"), em três fases: (1) migração versionada num schema só, com usuários separados; (2) cortar as 8 associações JPA e as 5 FKs entre módulos; (3) um schema e um usuário por módulo (`principios/database-isolation.md`). Fazer tudo de uma vez misturaria refatoração de domínio em 6 módulos com a troca do mecanismo de schema.

1. **V1 = o schema de hoje.** `pg_dump --schema-only` do banco local, sem as linhas de sessão (`\restrict`, `SET`, `set_config('search_path','')`, que quebrariam o Flyway). Banco com dados recebe a linha de base na versão 1 (`baseline-on-migrate`, Flyway 12.4.0); banco vazio é criado pela V1. Recriado num banco vazio, o schema sai igual ao de origem, salvo a forma textual dos 14 CHECK de enum (o Postgres reescreve o cast; mesmos valores).
2. **V2 = o que os scripts manuais faziam e o banco local não tinha.** O banco de origem estava sem 4 scripts de `docs/sql` (unicidades parciais da biblioteca, da safra ativa e do produtor; índice do feed dos relatórios), e o código já dependia deles (os adaptadores traduzem a recusa pelo nome do índice). A V2 os aplica de forma idempotente e derruba os 3 CHECK antigos de enum que os bancos de antes ainda podem ter. Onde os scripts já rodaram, ela passa sem mudar nada (testado).
3. **`ddl-auto=validate`.** O Hibernate não altera mais o banco. O dialeto sem CHECK continua, porque os testes em H2 ainda criam o schema pelo Hibernate.
4. **Usuários separados** (`db/bootstrap`): `safralogic_migrator` é dono da estrutura e roda o Flyway; `safralogic_app` só lê e grava, com `search_path` fixo, `statement_timeout` de 30 s (o maior comando medido, o DELETE de uma safra do ZARC com 542.105 linhas, levou 455 ms), `idle_in_transaction_session_timeout` de 60 s e `lock_timeout` de 10 s. A aplicação não tem acesso ao `flyway_schema_history` (callback `afterMigrate.sql` e REVOKE no bootstrap). As senhas vêm do ambiente, lidas com `\getenv`, e o bootstrap roda com `log_statement = 'none'`. Sem `FLYWAY_USER` e `DB_APP_USER`, tudo continua como antes.
5. **Testes:** `FlywayBaselineSchemaTest` (8) roda o bootstrap de verdade num Postgres 16 e usa os usuários reais, não o superusuário do container. Cobre o banco vazio, o banco de hoje (linha de base mais V2), o banco com os scripts manuais já aplicados, o validate e a recusa de DDL pela aplicação ("permission denied", "must be owner"). Ensaio numa cópia do banco local: bootstrap duas vezes (idempotente), linha de base mais V2 em 23 ms e validate aprovado.

Não feito nesta fase: rodar o bootstrap no banco de desenvolvimento e em produção (produção é deploy e espera o sim do Carlos, depois de comparar o `pg_dump --schema-only` de lá com a V1, só leitura).

## 11. Fase 3: schema e usuário por módulo, o que o inventário mostrou (25/11/2026)

Medido no main `e39ccaf6` (grep de `@Entity`/`@Table`, de SQL e JPQL e dos `@EventListener`).

**Módulos com tabela: 15, com 23 tabelas, cada tabela com um dono só.**
agrilibrary (agricultural_library), agrocalculator (soil_calculations), alert (alerts), cycle (cycles), farm (farms), field (fields), inventory (inventory_items, operation_inputs, stock_movements), operation (operations), producer (producers), reports (reports), soilanalysis (soil_analyses, soil_analysis_layers), sync (sync_tombstones), user (users, user_remote_wipe_requests), visit (visits, visit_diagnostic_item), zarc (zarc_cycle_plans, zarc_field_profiles, zarc_planting_windows, zarc_source_versions).

**Leituras que cruzam módulos (9):** `@Formula` de contagem em `FarmJpaEntity:85` (fields) e `ProducerJpaEntity:96` (farms); SQL e JPQL de dono pela fazenda em `FieldRepository` (60, 32, 36, 82, 93, 108), `OperationRepository` (farms, fields), `VisitRepository` (FieldJpaEntity); o feed `SyncFeedSource` (farms, fields, soil_analyses). Com um usuário por módulo, todas dariam "permission denied".

**Escritas que cruzam módulos na mesma transação (8 cascatas, `@EventListener` síncrono):** usuário → biblioteca e produtor; produtor → fazendas; fazenda → talhões; talhão → safras e operações; operação concluída/reaberta → estoque; laudo extraído → cálculo.

**Por que a Fase 3 se divide:**
- **3a, schema por módulo:** `ALTER TABLE ... SET SCHEMA` (metadado, sem reescrita) numa migração, `@Table(schema=...)`, `search_path` da aplicação com os 15 schemas. Um DataSource e uma transação, como hoje: as 8 cascatas continuam atômicas e as 9 leituras continuam funcionando. Ganho: fronteira física e caminho para a 3b.
- **3b, usuário, pool, EntityManager e transação por módulo** (receita `database-isolation.md`, itens 3, 4 e 8): as 8 cascatas deixam de ser atômicas. O `emater-api` aceita isso com `@TransactionalEventListener(AFTER_COMMIT)`, sem garantia de entrega. A garantia oficial do Spring (registro de publicação do Spring Modulith, tabela `event_publication`) só vale se a linha do evento for gravada na transação de quem publica; com DataSource por módulo o registro se liga a um DataSource só, sem propriedade para escolher outro (Context7 `/spring-projects/spring-modulith`, `JdbcEventPublicationAutoConfiguration`). Também pede 15 pools (3 conexões nos de pouco tráfego, item 8 do vault) e resolver as 9 leituras por porta.

Fontes: `~/ClaudeBrain/principios/database-isolation.md` (itens 3, 4, 5 e 8); `emater-api` (`FlywayMigrationConfig`, `FlywayMigrator`, listeners `AFTER_COMMIT`); Context7 `/spring-projects/spring-modulith` (events.adoc, appendix, schema v2 PostgreSQL, auto-configuração JDBC).

**Feito na 3a (branch `chore/fase3a-schemas`):** bootstrap cria os 15 schemas com o `safralogic_migrator` como dono e dá ao `safralogic_app` só CRUD em cada um; `search_path` das duas roles com os 16 schemas; migração V4 move as 23 tabelas com `ALTER TABLE ... SET SCHEMA` (idempotente, `lock_timeout` 5 s); as 23 entidades com `@Table(schema=...)`. Ensaio num PostgreSQL 16 descartável com as roles reais: bootstrap e V4 rodados duas vezes, 23 tabelas em 15 schemas, a aplicação grava e faz JOIN entre schemas pelo `search_path` e recebe "permission denied for schema farm" ao tentar DDL. A 3b fica para decisão do Carlos.

**Revisão do Opus da 3a (25/11/2026), dois achados altos reproduzidos e corrigidos:**
- O SQL nativo e os `@Formula` achavam a tabela só pelo `search_path` da role; banco sem bootstrap (o docker-compose de desenvolvimento conecta como `postgres`) dava 500 com `relation "fields" does not exist`. Correção: `spring.datasource.hikari.connection-init-sql` com o `SET search_path` em toda conexão do pool (Context7 `/spring-projects/spring-boot`, `DataSourceConfiguration`, que liga `spring.datasource.hikari.*` aos setters do HikariCP). Descartados: qualificar todo SQL nativo (consulta nova esqueceria) e `currentSchema` na URL (a URL vem de cada ambiente).
- Banco migrado pelo superusuário antes do bootstrap ficava com os schemas do superusuário; o migrator recebia "permission denied for schema" na migração seguinte. Correção: `ALTER SCHEMA ... OWNER TO safralogic_migrator` no laço do bootstrap.
- A migração dos schemas virou V5, depois da V3 e da V4 da Fase 2; a branch `chore/fase3a-schemas` (com V4) foi substituída por `chore/fase3a-sobre-fase2` e não entra no main. Migração depois da V5 escreve o schema, porque o Flyway não usa o caminho do pool.

**Decisão sobre a 3b (25/11/2026, pela tríade, aceita pelo Carlos):** a 3b inteira não é feita. Das 9 leituras do inventário, 6 já tinham virado consulta por id na Fase 2; das 3 que sobravam, as duas `@Formula` de contagem passam a vir pela porta do módulo dono, em lote (`FieldCountsByFarmReader`, `FarmCountsByProducerReader`), e o feed do sync fica como modelo de leitura declarado. O `NativeSqlModuleBoundariesTest` reprova SQL escrito à mão, `@Formula` ou JPQL que cite tabela ou entidade de outro módulo, com o feed como única exceção. Motivos para não separar usuário e pool: o registro de eventos do Spring Modulith liga-se a um DataSource só (Context7 `/spring-projects/spring-modulith`, `JdbcEventPublicationAutoConfiguration`) e as 8 cascatas perderiam a transação única; o mercado lê entre módulos pela API do dono ([Milan Jovanović, data boundaries](https://milanjovanovic.tech/blog/how-to-keep-your-data-boundaries-intact-in-a-modular-monolith)). Espalhar o feed por módulo daria 11 portas e junção por data em memória (nota `kiss`).

## Fontes

- [Guia de migração do Spring Boot 4.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide)
- [Release notes do Spring Boot 4.0](https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Release-Notes)
- [Introducing Jackson 3 support in Spring](https://spring.io/blog/2025/10/07/introducing-jackson-3-support-in-spring)
- [Spring Security 7, migração web](https://docs.spring.io/spring-security/reference/migration-7/web.html)
- Context7 `/spring-projects/spring-ai`: `upgrade-notes.adoc`, `api/chat-memory.adoc`, `api/session.adoc`, `api/session/concepts.adoc`, `api/session/jdbc.adoc`, `api/session/chat-client.adoc`, `api/chat/anthropic-migration.adoc`, `getting-started.adoc`
- Context7 `/spring-projects/spring-boot/v4.0.3`: properties-migrator
- [Spring AI 2.0.0 GA](https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now/), [2.1.0-M1](https://spring.io/blog/2026/09/25/spring-ai-2-1-0-M1-available-now/), [notícia do 2.1.0-RC1](https://letsdatascience.com/news/spring-ai-210-rc1-adds-session-memory-and-tool-confirmation-253f5890), [docs 2.1 session](https://docs.spring.io/spring-ai/reference/2.1/api/session.html)
- [springdoc-openapi](https://github.com/springdoc/springdoc-openapi)
- [OpenRewrite, Upgrade Spring Boot 4.0](https://docs.openrewrite.org/recipes/java/spring/boot4/upgradespringboot_4_0-community-edition)
- Vault: `~/ClaudeBrain/principios/safe-delivery.md` (itens 3 e 10), `~/ClaudeBrain/principios/testing-strategy.md` (Postgres real, não H2)
