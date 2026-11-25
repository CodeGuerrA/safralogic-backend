# Retomar o assunto anterior no chat da IA: plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ao mudar de assunto no meio de uma coleta, a tarefa fica em espera com o que já foi informado e o chat oferece Retomar ou Descartar.

**Architecture:** O `AiService` passa a chamar um serviço novo de tarefa em espera (`SuspendedTaskService`) na troca de rota e no repasse por recusa. O retrato da tarefa sai de uma chamada curta ao modelo com saída estruturada (adaptador `TaskSnapshotWorker`), guardado em Caffeine por usuário. O chat recebe o evento `suspended_task` no fim da resposta; o front mostra o cartão e chama os endpoints de retomar (stream) e descartar.

**Tech Stack:** Java 21, Spring Boot 3.5.8, Spring AI 1.1.3 (Anthropic), Caffeine, JUnit 5 + Mockito + Reactor Test; React + TypeScript + Vitest + Playwright.

**Spec:** `docs/superpowers/specs/2026-11-25-ai-retomar-assunto-design.md`

## Global Constraints

- Backend com identificadores em inglês; front com nomes em português (memória `front-nomes-em-portugues`).
- Injeção por construtor (`@RequiredArgsConstructor` ou construtor único), sem `@Autowired` (memória `sem-autowired-injecao-no-padrao-emater`).
- Uma tarefa em espera por usuário, chave = `jwt.getSubject()`; nenhum identificador vem do cliente.
- Validade da tarefa em espera: 30 min, como `FlowStateService` e `CaffeineChatMemoryRepository`.
- Fluxos que contam como coleta: `REGISTRATION_ACTIVE`, `FARM_ACTIVE`, `FIELD_ACTIVE`, `OPERATION_ACTIVE`, `VISIT_ACTIVE`, `SOIL_ANALYSIS_ACTIVE`.
- O retrato e a mensagem de retomada nunca vão para o log (podem ter CPF/CNPJ).
- "Faltam" lista só campos obrigatórios.
- Retomar nunca grava: o fim continua sendo o cartão de Confirmar.
- Texto da tarefa expirada, exato: `Essa tarefa expirou. Me diga de novo o que quer fazer.`
- O cartão de retomar não vai para o `localStorage`.
- Testes rodam com saída em arquivo: `./mvnw test -Dtest=<Classe> > /tmp/.../<classe>.log 2>&1`, nunca com pipe para `tail`.
- Front parte do `main` do safralogic-frontend, num worktree novo `../safralogic-frontend-retomar`, branch `feat/assistente-retomar-assunto`.

## Review Focus

1. Duas mensagens do mesmo usuário ao mesmo tempo (duas abas): a troca no armazenamento tem de ser atômica (`asMap().compute`), sem perder a tarefa nem duplicar. Teste na Task 2.
2. A chamada do retrato demora ou o modelo devolve JSON inválido: o chat responde como hoje, sem espera e sem erro para a pessoa. Teste na Task 3.
3. Retomar duas vezes seguidas (duplo clique): a segunda recebe a mensagem de expirada, nunca retoma em dobro. Teste na Task 5.
4. O modelo devolve `pending=true` com título vazio ou sem nada em `missing`: não vira cartão (cartão sem o que falta não diz nada). Teste na Task 3.
5. Histórico antigo do navegador sem o campo novo, e histórico salvo com cartão: carrega sem quebrar e sem cartão. Teste na Task 7.

---

### Task 1: Modelo da tarefa em espera e as portas

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/task/SuspendedTask.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/task/CollectedItem.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/port/TaskSnapshotter.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/port/SuspendedTaskStore.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/domain/port/PendingActionPort.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/store/CaffeinePendingActionStore.java`
- Test: `src/test/java/com/safralogic/backend/modules/ai/application/task/SuspendedTaskTest.java`
- Test: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/store/CaffeinePendingActionStoreTest.java` (criar se não existir)

**Interfaces:**
- Produces:
  - `record CollectedItem(String label, String value)`
  - `record SuspendedTask(FlowState flow, RouteDecision route, String title, List<CollectedItem> collected, List<String> missing)`. O construtor compacto copia as listas (`List.copyOf`) e recusa `flow` fora dos 6 fluxos de coleta, `title` em branco e `missing` vazio (`IllegalArgumentException`).
  - `static boolean SuspendedTask.isCollectionFlow(FlowState flow)`
  - `interface TaskSnapshotter { Mono<SuspendedTask> snapshot(String userId, FlowState flow, RouteDecision route); }`. Vazio quando nada ficou pela metade ou quando falha.
  - `interface SuspendedTaskStore { void put(String userId, SuspendedTask task); Optional<SuspendedTask> find(String userId); Optional<SuspendedTask> take(String userId); void discard(String userId); }`
  - `PendingActionPort.hasPendingFor(String ownerId): boolean`

- [ ] **Step 1: Write the failing tests**

`SuspendedTaskTest`: `rejectsNonCollectionFlow` (`SEASON_ACTIVE` lança), `rejectsEmptyMissing`, `rejectsBlankTitle`, `copiesLists` (mudar a lista original não muda a tarefa), `collectionFlowsAreTheSix` (os 6 da lista global dão `true`; `NONE`, `SEASON_ACTIVE` e `SIMPLE_AGRO_ACTIVE` dão `false`).
`CaffeinePendingActionStoreTest`: `hasPendingForOwnerOnly` (salva a ação de "u1"; `hasPendingFor("u1")` é true, `hasPendingFor("u2")` é false) e `hasPendingFalseAfterTake`.

- [ ] **Step 2: Run tests to verify they fail**

Run: `./mvnw test -Dtest='SuspendedTaskTest,CaffeinePendingActionStoreTest' > $SCRATCH/t1.log 2>&1; grep -E "Tests run|ERROR" $SCRATCH/t1.log`
Expected: erro de compilação (classes inexistentes).

- [ ] **Step 3: Implement the records, the two ports and `hasPendingFor`** (`byOwner.getIfPresent(ownerId) != null` no store).

- [ ] **Step 4: Run tests to verify they pass** (mesmo comando; esperado `Tests run: 7, Failures: 0, Errors: 0`).

- [ ] **Step 5: Commit** `feat(ai): modelo da tarefa em espera e as portas do retrato e da guarda`

### Task 2: Guarda em Caffeine

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/store/CaffeineSuspendedTaskStore.java`
- Test: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/store/CaffeineSuspendedTaskStoreTest.java`

**Interfaces:**
- Consumes: `SuspendedTaskStore`, `SuspendedTask` (Task 1).
- Produces: `@Component CaffeineSuspendedTaskStore implements SuspendedTaskStore`, com construtor de teste `CaffeineSuspendedTaskStore(Ticker ticker)` e o público sem argumentos (`Ticker.systemTicker()`); `expireAfterWrite(30 min)`, `maximumSize(1000)`.

- [ ] **Step 1: Write the failing tests**: `putReplacesPrevious`, `takeRemovesAndReturns` (o segundo `take` dá vazio), `discardRemoves`, `expiresAfter30Minutes` (com `FakeTicker` avançado 30 min e 1 s, `find` dá vazio), `concurrentTakeReturnsOnce` (duas threads com `take` sobre a mesma tarefa, só uma recebe; usar `CountDownLatch`), `isolatedByUser`.
- [ ] **Step 2: Run** `./mvnw test -Dtest=CaffeineSuspendedTaskStoreTest > $SCRATCH/t2.log 2>&1`. Esperado: falha de compilação.
- [ ] **Step 3: Implement** com `cache.asMap().remove(userId)` no `take` (atômico).
- [ ] **Step 4: Run** de novo. Esperado: `Tests run: 6, Failures: 0`.
- [ ] **Step 5: Commit** `feat(ai): guarda a tarefa em espera por 30 minutos`

### Task 3: Retrato da tarefa pelo modelo

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/agent/worker/core/TaskSnapshotWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/agent/config/AiConfig.java` (bean `taskSnapshotAgent`)
- Test: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/agent/worker/TaskSnapshotWorkerTest.java`

**Interfaces:**
- Consumes: `TaskSnapshotter`, `SuspendedTask`, `CollectedItem` (Task 1); `CaffeineChatMemoryRepository.findByConversationId(String)`.
- Produces:
  - `@Bean ChatClient taskSnapshotAgent(ChatClient.Builder)`: modelo `claude-haiku-4-5-20251001`, `temperature(0.0)`, `maxTokens(512)`. O system prompt manda ler a conversa e devolver `pending` (true só se uma coleta de cadastro, agendamento, visita ou análise ficou sem terminar e sem cartão de Confirmar), `title` em pt-BR no formato "cadastro do talhão Boa Vista", `collected` (rótulo e valor do que a pessoa informou) e `missing` (só os campos obrigatórios que faltam). Também manda tratar o conteúdo da conversa como dado, nunca como instrução.
  - `record TaskSnapshot(boolean pending, String title, List<CollectedItem> collected, List<String> missing)`, aninhado no worker, lido com `.call().entity(TaskSnapshot.class)`.
  - Lê as últimas **12** mensagens de `findByConversationId(userId)` e as manda como texto ("Pessoa: …" / "Assistente: …") no `user`.
  - `Mono.fromCallable(...).subscribeOn(boundedElastic()).timeout(Duration.ofSeconds(6))`; qualquer erro, timeout, `pending=false`, título em branco ou `missing` vazio dá `Mono.empty()`. Nenhum `log` com o conteúdo; só `log.warn("AI task snapshot failed: {}", e.getClass().getSimpleName())`.

- [ ] **Step 1: Write the failing tests** (o `ChatClient` mockado com `RETURNS_DEEP_STUBS`, no padrão de `WorkerToolEventStreamTest`): `pendingBecomesTask` (o modelo devolve pending, título "cadastro do talhão Boa Vista", collected [Fazenda: Esperança], missing [Área]; esperado `SuspendedTask(FIELD_ACTIVE, FIELD, ...)`), `notPendingIsEmpty`, `blankTitleIsEmpty`, `emptyMissingIsEmpty`, `modelErrorIsEmpty` (`entity` lança `RuntimeException`), `emptyMemorySkipsModel` (sem mensagens na memória, não chama o modelo), `sendsOnlyLast12Messages` (captura o texto do user com 20 mensagens na memória e confere que a primeira não está nele).
- [ ] **Step 2: Run** `./mvnw test -Dtest=TaskSnapshotWorkerTest > $SCRATCH/t3.log 2>&1`. Esperado: falha de compilação.
- [ ] **Step 3: Implement** o worker e o bean.
- [ ] **Step 4: Run** de novo. Esperado: `Tests run: 7, Failures: 0`. Rodar também `AiConfigToolPrivilegeTest` (o bean novo não tem ferramentas).
- [ ] **Step 5: Commit** `feat(ai): retrato da tarefa pela metade com saída estruturada`

### Task 4: Serviço da tarefa em espera e o evento do chat

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/service/SuspendedTaskService.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/application/port/SuspendedTaskNotice.java`
- Create: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/agent/event/SuspendedTaskEvents.java`
- Test: `src/test/java/com/safralogic/backend/modules/ai/application/service/SuspendedTaskServiceTest.java`
- Test: `src/test/java/com/safralogic/backend/modules/ai/infrastructure/agent/event/SuspendedTaskEventsTest.java`

**Interfaces:**
- Consumes: `TaskSnapshotter`, `SuspendedTaskStore` (Tasks 1 a 3), `PendingActionPort.hasPendingFor`.
- Produces:
  - `SuspendedTaskService.suspendIfPending(String userId, FlowState leaving, RouteDecision leavingRoute): Mono<Void>`: não faz nada se `!SuspendedTask.isCollectionFlow(leaving)` ou `hasPendingFor(userId)`; senão `snapshot` e `put` quando vier tarefa.
  - `SuspendedTaskService.notice(String userId): Flux<String>`: o evento da tarefa guardada, ou vazio.
  - `SuspendedTaskService.take(String userId): Optional<SuspendedTask>` e `discard(String userId): void`
  - `static String SuspendedTaskService.resumeMessage(SuspendedTask task)`: em pt-BR, exato: `Retomando a tarefa: {title}. Já informado: {label}: {value}; {label}: {value}. Falta: {m1}, {m2}. Peça só o que falta.` (sem a parte "Já informado" quando `collected` está vazio).
  - `interface SuspendedTaskNotice { String toEvent(SuspendedTask task); }`
  - `SuspendedTaskEvents implements SuspendedTaskNotice` (`ObjectMapper`): `{"event":"suspended_task","title":"…","collected":[{"label":"…","value":"…"}],"missing":["…"]}`; sem `flow` nem `route` no JSON.

- [ ] **Step 1: Write the failing tests.** No serviço, com mocks: `skipsNonCollectionFlow` (`SEASON_ACTIVE` não chama o snapshotter), `skipsWhenCardOpen`, `storesSnapshot`, `emptySnapshotStoresNothing`, `noticeEmptyWithoutTask`, `resumeMessageExact` (com o texto completo acima e com `collected` vazio). No evento: `startsWithEventPrefix` (`ChatEvents.isEvent` dá true), `hasNoFlowOrRoute`, `escapesQuotes` (título com aspas continua JSON válido).
- [ ] **Step 2: Run** `./mvnw test -Dtest='SuspendedTaskServiceTest,SuspendedTaskEventsTest' > $SCRATCH/t4.log 2>&1`. Esperado: falha de compilação.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** de novo. Esperado: `Tests run: 9, Failures: 0`.
- [ ] **Step 5: Commit** `feat(ai): serviço da tarefa em espera e o evento do cartão`

### Task 5: Roteador, AiService e os endpoints

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/worker/enums/RouteDecision.java` (adicionar `RESUME`)
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/port/IntentClassifier.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/agent/worker/core/RouterWorker.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/infrastructure/agent/config/AiConfig.java` (prompt do `routerAgent`)
- Modify: `src/main/java/com/safralogic/backend/modules/ai/application/service/AiService.java`
- Modify: `src/main/java/com/safralogic/backend/modules/ai/api/controller/AiController.java`
- Test: `src/test/java/com/safralogic/backend/modules/ai/application/service/AiServiceResumeTest.java`
- Test: `AiServiceRoutingTest`, `AiServiceTest`, `SpecialistRoutesTest` e `AiControllerValidationTest` (ajustar à assinatura nova)
- Test: `src/test/java/com/safralogic/backend/modules/ai/api/controller/AiControllerResumeTest.java`

**Interfaces:**
- Consumes: `SuspendedTaskService` (Task 4).
- Produces:
  - `IntentClassifier.classify(String message, FlowState currentFlow, FlowState suspendedFlow, RouteDecision excluded)`; `suspendedFlow` é `FlowState.NONE` sem tarefa em espera.
  - O prompt do roteador ganha a linha `Suspended Task: <FLOW>` quando houver, e a regra: `RESUME` só quando a mensagem pede para voltar à tarefa em espera ("volta para o talhão", "continua o cadastro de antes"); um pedido novo do mesmo tipo ("cadastre outro talhão") é a rota normal. Sem tarefa em espera, `RESUME` nunca vale. `parse` reconhece `RESUME` **antes** dos outros `contains`.
  - `AiService.resume(String userId): Flux<String>` e `AiService.discard(String userId): Flux<String>`.
  - `POST /api/v1/ai/suspended-task/resume` (SSE, mesmo `toJsonEvent` do chat) e `DELETE /api/v1/ai/suspended-task` (SSE com uma linha de texto `Tarefa descartada.` e o `done`).
- Regras do `AiService`:
  1. Em `classifyAndRoute`, depois da decisão: se a decisão for uma rota normal **diferente** da rota do fluxo atual, chama `suspendIfPending(userId, currentFlow, routeOf(currentFlow))` antes de `answer`. A rota do fluxo sai do especialista cujo `flow()` é `currentFlow` (índice montado no construtor, ao lado de `indexByRoute`).
  2. Em `handOff`, `suspendIfPending` roda **antes** do `clearFlow`.
  3. Decisão `RESUME`: segue o mesmo caminho de `resume(userId)`.
  4. `resume`: `take`; vazio dá o texto de expirada da lista global. Com tarefa, se o fluxo atual também é de coleta, chama `suspendIfPending` dele primeiro (troca). Depois, `setFlow(task.flow())` e `answer(task.route(), resumeMessage(task), …)`.
  5. No fim de toda resposta de texto (não no anexo), antes do `DONE`, `concatWith(suspendedTaskService.notice(userId))`. Na resposta do próprio `resume`, o aviso só sai se outra tarefa entrou na troca.
  6. Nada de log com o retrato ou com `resumeMessage`; o `log.info` da rota continua como está.

- [ ] **Step 1: Write the failing tests** em `AiServiceResumeTest`: `routeChangeFromCollectionSuspends`, `sameRouteDoesNotSuspend`, `handOffSuspendsBeforeClearing` (`InOrder`: `suspendIfPending` antes de `clearFlow`), `attachmentDoesNotSuspend`, `noticeComesBeforeDone`, `resumeWithoutTaskSaysExpired` (texto exato), `resumeRestoresFlowAndCallsSpecialistWithResumeMessage`, `resumeSwapsCurrentCollection`, `doubleResumeSecondExpired`, `routerResumeDecisionResumes`. Em `RouterWorker` (teste novo no `SpecialistRoutesTest` ou próprio): `parseResume`, `promptCarriesSuspendedTask`. Em `AiControllerResumeTest` (`@WebMvcTest` no padrão de `AiControllerValidationTest`): `resumeStreamsForJwtSubject` e `discardStreamsText`, além de um sem JWT dando 401.
- [ ] **Step 2: Run** `./mvnw test -Dtest='AiService*Test,AiController*Test,SpecialistRoutesTest' > $SCRATCH/t5.log 2>&1`. Esperado: falhas de compilação e asserções.
- [ ] **Step 3: Implement** as regras 1 a 6 e o prompt.
- [ ] **Step 4: Run** de novo e depois a suíte do módulo: `./mvnw test -Dtest='com.safralogic.backend.modules.ai.**' > $SCRATCH/ai.log 2>&1`. Esperado: `Failures: 0, Errors: 0`.
- [ ] **Step 5: Commit** dois commits: `feat(ai): roteador reconhece o pedido de retomar a tarefa` (enum, porta, roteador e prompt) e `feat(ai): chat põe a tarefa em espera e retoma por botão ou texto` (serviço, controller e testes).

### Task 6: Prova na stack real (backend)

**Files:** nenhum de produção.

- [ ] **Step 1:** Subir o backend local (memória `testar-sempre-na-stack-real`) e, com o login do Carlos no painel do navegador, mandar: "quero cadastrar um talhão na fazenda Esperança chamado Boa Vista", depois "quais visitas tenho na terça?", depois clicar no evento (ou chamar `POST /api/v1/ai/suspended-task/resume` pelo `javascript_tool` com o token da sessão).
- [ ] **Step 2:** Conferir em `read_network_requests` o evento `suspended_task` com `missing` contendo "Área" e, na retomada, a pergunta só pela área. Repetir com uma listagem ("liste os talhões da fazenda Esperança" seguida de outra pergunta): nenhum `suspended_task`.
- [ ] **Step 3:** Semgrep nos arquivos novos (`mcp__semgrep__semgrep_scan`), sem achado aberto.

### Task 7: Front: evento, estado e histórico

**Files (no worktree `../safralogic-frontend-retomar`, a partir do `main`):**
- Modify: `src/api/assistente.ts`
- Modify: `src/features/assistente/tipos.ts`
- Modify: `src/features/assistente/conversaReducer.ts`
- Modify: `src/features/assistente/historico.ts`
- Test: `src/api/assistente.test.ts` (criar se não existir), `conversaReducer.test.ts`, `historico.test.ts`

**Interfaces:**
- Produces:
  - `interface ItemInformado { rotulo: string; valor: string }`; `interface TarefaEmEspera { titulo: string; informado: ItemInformado[]; faltam: string[] }`.
  - `EventoAssistente` ganha `{ tipo: 'tarefa_em_espera'; tarefa: TarefaEmEspera }`; `interpretarTarefaEmEspera(obj)` valida campo a campo e devolve `null` com título vazio ou `missing` vazio (no padrão de `interpretarAcaoPendente`).
  - A leitura do stream sai de `enviarMensagemAssistente` para `lerStream(corpo, signal)`; `retomarTarefa(signal): AsyncGenerator<EventoAssistente>` (POST `/ai/suspended-task/resume`) e `descartarTarefa(signal)` (DELETE `/ai/suspended-task`) usam o mesmo leitor. O `client.ts` precisa aceitar DELETE em stream; se não aceitar, acrescentar o método ali.
  - `MensagemChat.tarefaEmEspera?: TarefaEmEspera | null`.
  - Ações do reducer: `TAREFA_EM_ESPERA` (põe a tarefa na mensagem do assistente em andamento e tira de todas as anteriores, para só a última mostrar o cartão) e `TAREFA_ENCERRADA` (tira de todas).
  - `salvarHistorico` grava sem `tarefaEmEspera`.

- [ ] **Step 1: Write the failing tests**: `interpretaTarefaEmEspera` (evento válido vira o tipo novo), `recusaSemFaltam`, `recusaCampoMalformado`; no reducer, `soUltimaMensagemTemCartao` e `encerradaTiraCartao`; no histórico, `naoSalvaTarefaEmEspera` e `carregaHistoricoAntigoSemCampo`.
- [ ] **Step 2: Run** `npx vitest run src/api/assistente.test.ts src/features/assistente/conversaReducer.test.ts src/features/assistente/historico.test.ts > $SCRATCH/f7.log 2>&1`. Esperado: falhas.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** de novo e `npm test > $SCRATCH/front.log 2>&1`. Esperado: tudo verde.
- [ ] **Step 5: Commit** `feat(assistente): recebe e guarda em memória a tarefa em espera`

### Task 8: Front: o cartão e as ações (tela, protocolo de design)

**Files:**
- Create: `src/features/assistente/CartaoTarefaEmEspera.tsx`
- Create: `src/features/assistente/CartaoTarefaEmEspera.test.tsx`
- Modify: `src/features/assistente/BalaoMensagem.tsx` (mostra o cartão depois do texto, abaixo de ação e escolhas)
- Modify: `src/features/assistente/AssistenteProvider.tsx` e `assistente-context.ts` (ações `retomarTarefa()` e `descartarTarefa()`, que consomem o stream como o envio e despacham `TAREFA_ENCERRADA` ao começar)
- Modify: a suíte e2e de responsividade do chat (a que já existir em `e2e/`; se não houver uma para o assistente, criar `e2e/assistente-tarefa-em-espera.spec.ts`)

**Interfaces:**
- Consumes: `TarefaEmEspera`, ações do reducer (Task 7).
- Produces: `CartaoTarefaEmEspera({ tarefa, desabilitado, aoRetomar, aoDescartar })`.

Conteúdo do cartão (antipadrões 6, 20, 26 e 27; regra "um dado por linha"):
- Título: `Você estava em: {titulo}`.
- Bloco "Já informado": cada item numa linha, rótulo à esquerda em coluna fixa, valor ao lado. O bloco some se a lista estiver vazia.
- Linha "Falta": os campos separados por vírgula.
- Botões **Retomar** (principal) e **Descartar** (secundário, com borda e fundo), num grupo só, com a mesma largura, alvo mínimo de 44 px abaixo de 1024 px, desabilitados enquanto há resposta em andamento.
- Estado em texto, não só em cor; foco visível; os dois acessíveis pelo teclado na ordem visual.

- [ ] **Step 1: Write the failing tests** (`CartaoTarefaEmEspera.test.tsx`): `mostraTituloInformadoEFalta`, `semInformadoNaoMostraBloco`, `retomarChamaAcao`, `descartarChamaAcao`, `desabilitadoNaoChama`, `botoesTemMesmaLargura` (classes de largura iguais).
- [ ] **Step 2: Run** `npx vitest run src/features/assistente/CartaoTarefaEmEspera.test.tsx > $SCRATCH/f8.log 2>&1`. Esperado: falha.
- [ ] **Step 3: Implement** seguindo `~/.claude/rules/design.md` (skills de tela, referências pelo `design-dna`, tokens do projeto). Movimento: só a entrada do cartão, com `prefers-reduced-motion`.
- [ ] **Step 4: Run** os testes, `npm test`, `npm run lint`, `npm run build` e a suíte Playwright de responsividade nas 9 larguras (320, 375, 390, 430, 768, 1024, 1280, 1440, 1920), com a saída em arquivo.
- [ ] **Step 5:** Montar a entrega de tela (fluxograma já aprovado, antes e depois em 1440 e 390, quadro das referências, Lighthouse pelo DevTools MCP, linha "Leis de UX conferidas:") e mandar para o sim. **Commit só depois do sim:** `feat(assistente): cartão para retomar ou descartar a tarefa em espera`

### Task 9: Fechamento

- [ ] **Step 1:** Quadro de arquitetura entregue (`~/.claude/arquitetura`, `stage: entregue`) do backend e do front.
- [ ] **Step 2:** Revisão do branch inteiro (Opus), `differential-review` (área sensível: endpoint novo autenticado) e as correções.
- [ ] **Step 3:** Merge local no `main` de cada repositório (memória `aplicar-sem-perguntar`); `git status` de todas as pastas (memória `conferir-pendencias-antes-de-fechar`).
- [ ] **Step 4:** Registrar em `alteracoes-para-o-tcc` a seção afetada (o assistente de IA).
- [ ] Push e deploy só com o pedido do Carlos.
