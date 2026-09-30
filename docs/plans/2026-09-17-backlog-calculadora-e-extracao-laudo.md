# Backlog — Expansão da calculadora agronômica e da extração do laudo

> Cards prontos para o Trello. Cada card traz: **Por quê**, **Critérios de aceite** (checklist), **Fonte**, **Âncoras no código**, **Tamanho** (P ≈ meio dia · M ≈ 1-2 dias · G ≈ 3-5 dias), **Depende de** e **Etiquetas**.
> Data: 2026-09-17. Pesquisa: código atual dos módulos `agrocalculator` e `soilanalysis`, web search e docs do Spring AI 1.1.x (Context7).

## O que existe hoje (base para os cards)

| Área | Estado observado |
|---|---|
| Calculadora | 4 cálculos: índices do complexo sortivo (SB, t, T, V%, m%), calagem por V% (Cerrado/SE), calagem por SMP (RS/SC, Tabela 6.2 da ed. 2004), gesso por argila (CT 32). `SoilSample` só tem Ca, Mg, K, Na, Al, H+Al. |
| Extração | Spring AI 1.1.3 + `claude-sonnet-4-6`, saída tipada via `.entity(ExtractedSoilReport.class)`. Lê Ca, Mg, K, Na, Al, H+Al, argila, pH água, SMP, MO, P e índices declarados. Reconfere SB, T e V% com tolerância de 5%. |
| Lacunas visíveis | m% declarado é lido mas **não reconferido**; sem faixas de sanidade; sem P por método (resina × Mehlich); sem pH CaCl2, S, micronutrientes, areia/silte; `ExtractionStatus.REVIEWED` existe mas **nenhum endpoint o produz**; referências desatualizadas (RS/SC 2004 → 2016; SP sem Boletim 100 ed. 2022). |

## Regras que valem para todo card (colar na descrição do quadro)

- `BigDecimal` criado de `String`; toda `divide`/`setScale` com escala e `RoundingMode` explícitos (`HALF_EVEN` padrão do vault; `HALF_UP` só onde o manual arredonda assim).
- Toda fórmula nova entra em `AgronomicMethod` com **nome, fórmula, fonte bibliográfica e premissas** — sem fonte, não entra.
- Teste unitário usa **exemplo numérico do próprio manual** como oráculo, não um valor calculado pela implementação.
- Identificadores em inglês; texto voltado ao agrônomo em pt-BR.
- Domínio sem anotação de framework; adapters implementam ports.

---

## Lista 0 — Segurança (antes de qualquer card novo)

### SEC-01 · Posse do talhão nos endpoints de laudo (IDOR) — ✅ corrigido em 2026-09-28
**Por quê:** encontrado na EXT-08 (2026-09-28). Sete endpoints de `SoilAnalysisController` não conferem se o talhão do laudo é do usuário do token: listar por talhão, listar por ciclo, buscar por id, listar camadas, baixar o PDF (por `objectKey`), excluir e enviar. Qualquer usuário logado que saiba ou adivinhe um id vê, baixa e **exclui** o laudo de outro produtor. Revisar camada e reprocessar (EXT-08) já conferem.
**Critérios de aceite**
- [ ] Todos os endpoints de laudo conferem a posse pelo `FieldModuleFacade.findFieldById(fieldId, userId)` (o padrão dos cálculos do talhão); outro usuário recebe 404, sem revelar que o laudo existe.
- [ ] O PDF deixa de ser baixado só pela `objectKey`: a rota passa pelo id do laudo (posse conferida) ou a chave é validada contra um laudo do usuário.
- [ ] Teste por endpoint: dono acessa; outro usuário recebe 404 e nada é alterado (em especial no excluir).
- [ ] Varredura dos demais módulos por endpoints com id e sem `userId` (mesmo padrão).
**Âncoras:** `SoilAnalysisController`, `FindSoilAnalysisService`, `ListSoilAnalysesService`, `ListSoilAnalysesByCycleService`, `ListSoilAnalysisLayersService`, `GetSoilAnalysisPdfService`, `DeleteSoilAnalysisService`, `UploadSoilAnalysisService`; padrão em `SaveSoilCalculationService` e `ReviewSoilAnalysisLayerService`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** segurança, extração, API

---

### SEC-02 · Posse do talhão em visitas e ciclos (IDOR, mesmo padrão da SEC-01) — ✅ corrigido em 2026-09-29
**Por quê:** varredura da SEC-01 (2026-09-28). Sem conferir o dono do talhão: `VisitController` — listar por ciclo e por talhão, buscar, finalizar, excluir, enviar foto e **baixar foto pela objectKey**; `CycleController` — criar ciclo no talhão, finalizar, buscar e listar por talhão.
**Critérios de aceite**
- [x] Mesmo desenho da SEC-01: facade como porta única e um guarda por módulo, com a regra do `FieldModuleFacade.findFieldById(fieldId, userId)`; outro usuário recebe 404.
- [x] Foto de visita baixada só se a chave for de uma visita do usuário.
- [x] Teste por endpoint: dono acessa; outro usuário recebe 404 e nada é alterado.
**Como ficou:** `CycleAccessGuard` e `VisitAccessGuard`; as fachadas exigem o usuário em toda operação (não sobra busca sem dono). Foto só com login e só se a chave estiver, exatamente, numa visita do usuário. Rotas de foto e de PDF saíram do `permitAll`.
**Achados no caminho (corrigidos):** (1) chave de foto `fotos-{dia}-{posição}` colidia entre visitas do mesmo dia — o segundo upload sobrescrevia o arquivo do primeiro; agora leva UUID e a extensão do cliente é filtrada. (2) Editar a visita aceitava chave de foto nova — dava para "adotar" a foto de outro usuário; agora só remove/reordena. (3) Relatório de IA buscava o ciclo sem dono.
**Âncoras:** `VisitController`, `CycleController`, `SoilAnalysisAccessGuard` (modelo).
**Tamanho:** M · **Depende de:** — · **Etiquetas:** segurança, API

### SEC-03 · Usuários: definir senha sem login e rotas administrativas sem papel (CRÍTICO) — ✅ corrigido em 2026-09-28
**Por quê:** varredura da SEC-01 (2026-09-28). (1) `PUT /users/{id}/set-password` é `permitAll` e só confere se o usuário existe: quem souber o id (sub do Keycloak) define a senha de qualquer conta — tomada de conta. A rota é pública porque o primeiro acesso (login responde 428) chama ela antes de haver token. (2) Em `UserController`, o `@PreAuthorize("hasRole('DEV')")` está comentado ("removido temporariamente para testes"): qualquer usuário logado exclui usuário, reativa, troca e-mail e **concede papéis**.
**Critérios de aceite**
- [x] Definir senha do primeiro acesso exige prova: a senha temporária atual, ou um token de uso único e curto emitido junto do 428 do login (decidir com o Carlos).
- [x] Rotas administrativas de usuário exigem o papel de administrador (reativar o `@PreAuthorize` com o papel certo) ou o próprio usuário, conforme a rota.
- [x] Testes: sem prova → recusa; outro usuário/sem papel → 403; o fluxo do primeiro acesso continua funcionando ponta a ponta (tela `DefinirSenhaPage`).
**Decisão (Carlos, 2026-09-28):** prova pela senha temporária. Aceita só quando o login com ela cai em "troca obrigatória"; toda recusa é o mesmo 401. No front, a senha digitada no login (428) segue só em memória até a tela; recarregou, a tela pede a do e-mail.
**Como ficou:** `@EnableMethodSecurity` ligado; excluir, reativar e papéis exigem `DEV`; e-mail e senha aceitam o próprio usuário (`sub` do token, bean `userAccess`) ou `DEV`. Recuperação de senha segue sem a prova extra (já provada pelo código).
**`POST /users` (decisão do Carlos, 2026-09-28):** deixou de ser público — criar conta exige `DEV` (antes, qualquer um sem login criava conta e disparava o e-mail de boas-vindas; o front não usa a rota).
**Âncoras:** `SecurityConfig` (permitAll de set-password), `UserController`, `UserPermanentPasswordService`, `AuthFacadeImpl`; no front, `src/api/auth.ts` (`definirSenhaPermanente`) e `src/api/config.ts` (`PUBLIC_PATTERNS`).
**Tamanho:** M · **Depende de:** decisão do fluxo de primeiro acesso · **Etiquetas:** segurança, autenticação

### SEC-04 · Ferramentas do assistente de IA recebem o `userId` do próprio modelo — ✅ corrigido em 2026-09-29
**Por quê:** achado na SEC-02 (2026-09-29). As ferramentas (`ReportTools`, `SoilAnalysisTools`, `FieldTools`, `OperationTools`…) pedem o `userId` como `@ToolParam` — quem preenche é o modelo. Um pedido do usuário ou texto injetado ("use o userId X") troca o dono e lê ou altera dados de outra conta. `getOperationLogs` nem pede usuário. O `SimpleAgroWorker` já passa `userId` no `toolContext`: é o caminho certo.
**Critérios de aceite**
- [x] Nenhuma ferramenta recebe `userId` como parâmetro do modelo: o usuário vem do `ToolContext` preenchido pelo servidor (a partir do JWT da requisição).
- [x] Toda ferramenta que lê ou altera dado de talhão, visita, ciclo, operação ou laudo passa pela fachada com o usuário (regras das SEC-01/02).
- [x] Teste: ferramenta chamada com contexto do usuário A não lê dado do usuário B, mesmo se o prompt pedir outro id.
**Como ficou:** `ExtractUtils.requireUserId(toolContext)` em toda ferramenta; os workers montam o contexto com `ExtractUtils.toolContext(requestId, userId)` (o sub do JWT). O Spring AI não envia o `ToolContext` ao modelo (doc oficial, "Tool Context"). Prompts sem o id e com a ordem de nunca pedir nem aceitar um. `getOperationLogs` confere a posse do ciclo.
**Fica como observação (sem risco de dado de usuário):** `SimpleAgroTools` chama de `userId` o `requestId` usado como chave de memória dos subagentes da Embrapa.
**Âncoras:** `ai/infrastructure/tools/**`, workers em `ai/application/worker/**` (`.toolContext(...)`), `AiConfig`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** segurança, IA

---

## Lista 1 — Calculadora: fórmulas novas

### CALC-01 · Relações entre bases e participação de cada cátion na CTC — ✅ implementado em 2026-09-18
**Por quê:** é a primeira leitura que o agrônomo faz depois do V%. Só precisa do `SoilSample` atual — zero mudança de contrato.
**Critérios de aceite**
- [x] Novo cálculo `CationBalance` devolve Ca/Mg, Ca/K, Mg/K, (Ca+Mg)/K e a participação de Ca, Mg e K na CTC a pH 7 (`100 × cátion / T`).
- [x] Cada relação vem com classe de interpretação (`BELOW_RANGE`, `ADEQUATE`, `ABOVE_RANGE`) e a faixa usada (`adequateLowerBound`/`adequateUpperBound`).
- [x] Faixas fixadas em **uma** fonte citada no `AgronomicMethod.CATION_BALANCE` (ver nota abaixo).
- [x] Divisor zero (K = 0 ou Mg = 0) devolve `null` na relação, com `reason`, sem exceção.
- [x] Endpoint `POST /api/v1/agro-calculations/cation-balance` + versão persistida em `POST /fields/{fieldId}/agro-calculations/cation-balance`.
- [x] Testes com o exercício resolvido do manual como oráculo (`CationBalanceCalculatorTest`).
**Fonte escolhida:** LOPES, A. S.; GUILHERME, L. R. G. *Interpretação de análise de solo: conceitos e aplicações*. Ed. rev. São Paulo: ANDA, 2004 (Boletim Técnico, 2) — participações Ca 60-70 %, Mg 10-20 %, K 2-5 % (balanço teórico ideal) e Tabela 5A (adaptada de Sousa & Lobato, 2002) para Ca/Mg 2-10, Ca/K 15-25, Mg/K 5-15, (Ca+Mg)/K 20-30.
**Nota de pesquisa (2026-09-18):** o Embrapa Doc. 206 (2015), citado originalmente, **não traz** relações entre cátions nem participação na CTC (só V %, PST, m % e teores absolutos — Tabela 4); por isso não pôde ser a fonte. Os valores de exemplo do card (Ca 50-70 %; Ca/Mg 3-5) não batem com nenhuma fonte única encontrada e foram substituídos pelos da fonte escolhida.
**Efeito colateral corrigido:** o Hibernate gerava `CHECK (method IN (...))` para `@Enumerated(STRING)` e o `ddl-auto=update` não recria a constraint — qualquer método novo falhava no insert (`LIMING_SMP_INDEX` já estava fora). `SoilCalculationJpaEntity.method` passou a usar `AgronomicMethodConverter`; em cada banco já existente é preciso rodar uma vez `ALTER TABLE soil_calculations DROP CONSTRAINT soil_calculations_method_check;` (feito no dev local).
**Âncoras:** `domain/service/CationBalanceCalculator.java`, `domain/enums/CationBalanceRange.java`, `domain/enums/AgronomicMethod.java`, `api/controller/AgroCalculationController.java`, `api/controller/SoilCalculationHistoryController.java`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-02 · PST — saturação por sódio e alerta de sodicidade — ✅ implementado em 2026-09-25
**Por quê:** `SoilSample` já recebia Na, mas nada era feito com ele. Em áreas irrigadas e no semiárido é a variável que decide gesso.
**Critérios de aceite**
- [x] `PST = 100 × Na / T` (CTC potencial), arredondado a 1 casa, devolvido junto dos índices do complexo sortivo quando Na foi informado.
- [x] Classe: `NORMAL` (< 6 %), `ATTENTION` (6 % a < 15 %), `SODIC` (≥ 15 %) — faixas e fonte registradas no `AgronomicMethod.SOIL_FERTILITY_INDICES`.
- [x] Sem Na → campo `null`, sem erro (a tela mostra "exige o sódio no laudo").
- [x] `SoilFertilityIndicesResponse` ganha `sodiumSaturation`, `sodiumSaturationClass` e `sodiumSaturationDescription` (aditivo, compatível).
- [x] Frontend: item PST na aba Índices, com a interpretação por extenso.
**Fonte:** EMBRAPA. Guia prático para interpretação de resultados de análises de solos. Aracaju: Embrapa Tabuleiros Costeiros, 2015 (Documentos, 206) — fórmula na p. 11, faixas na Tabela 4 e limite do solo sódico na Tabela 2. O critério de PST ≥ 15 remonta a RICHARDS (USDA Agriculture Handbook 60, 1954), citado pela Tabela 2.
**Ressalva registrada nas premissas:** `SODIC` é **alerta**, não diagnóstico — a classificação de solo sódico exige também condutividade elétrica do extrato de saturação, RAS e pH, que a calculadora não recebe.
**Âncoras:** `SoilSample.sodiumSaturation()`, `domain/enums/SodiumSaturationClass.java`, `SoilFertilityIndicesCalculator.java`, `SoilFertilityIndicesResponse.java`; no front, `AbaIndices.tsx`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-03 · Calagem pelo método do alumínio e do Ca+Mg (Minas Gerais, 5ª Aproximação) — ✅ concluída em 2026-09-29 (backend e tela)
**Por quê:** MG hoje cai em `SoilRegion.CERRADO` e recebe só saturação por bases. A CFSEMG indica este método junto do V%, e ele é o usado em café e eucalipto.
**Critérios de aceite**
- [x] `NC (t/ha) = Y × [Al − (mt × t / 100)] + [X − (Ca + Mg)]`, com `mt` (m% máximo tolerado pela cultura) e `t` (CTC efetiva); quando `mt` não é informado, usar a forma simplificada `Y × Al + [X − (Ca+Mg)]`.
- [x] `Y` derivado do teor de argila (faixas da 5ª Aproximação) e `X` informado por cultura (enum ou valor livre com limites).
- [x] Parcela negativa vira zero (Ca+Mg já acima de X não desconta).
- [x] Correção por PRNT (`100 / PRNT`) igual ao método por V%.
- [x] `SoilRegion` passa a ter `MINAS_GERAIS` com aviso de método próprio; SP/GO/MT etc. continuam em `CERRADO`.
- [x] Novo `AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM` com fonte e premissas.
- [x] Teste com o exemplo numérico da 5ª Aproximação.
**Como ficou (decisões conferidas no manual, cap. 8, p. 44–53):**
- **Y por interpolação linear nos quadros do manual**, pelo P-rem quando informado (o manual o prefere) e, sem ele, pela argila de 0–20 cm. As equações contínuas que o manual também traz foram descartadas: não reproduzem o exemplo resolvido (diferença de até 0,04 no Y).
- **CA e CD separadas, cada uma zero quando negativa** (observações do manual): Al abaixo do tolerado não desconta o Ca+Mg que falta, e Ca+Mg acima de X não desconta a CA.
- **Quadro 8.1 inteiro** (`LimingCrop`, 62 culturas: mt, X, Ve, limite por aplicação e observação). A cultura preenche mt e X, que continuam editáveis; dose acima do limite da cultura gera aviso para parcelar.
- **`MINAS_GERAIS` aceita os dois métodos** (`acceptedLimingMethods`: V% como padrão e Al/Ca+Mg); a tela marca as duas teclas como "método da região".
- **Argila da calagem em campo próprio (0–20 cm)**, separado da argila de 20–40 cm do gesso; recebida em % ou g/kg, convertida no backend.
- Oráculos: exemplo do cafeeiro (p. 51) — argila 60% → Y 3, NC 4,94 t/ha; P-rem 9,4 → Y 2,96, NC 4,92 t/ha — e solo 8 de Urrea Ramírez (UFV) → 0,21 t/ha. Conferido também na stack real, com gravação no histórico.
**Observação que ficou (pré-existente, fora do card):** preencher a calculadora pelo laudo leva a argila da camada escolhida (em geral 0–20 cm) também para o campo do gesso, que deveria ser de 20–40 cm.
**Fonte:** CFSEMG. Recomendações para o uso de corretivos e fertilizantes em Minas Gerais — 5ª Aproximação. Viçosa, 1999.
**Âncoras:** `LimingRequirementCalculator.java` (padrão a copiar), `SoilRegion.java`, `AgronomicMethod.java`, `LimingRequirementDomainRequest.java`.
**Tamanho:** M · **Depende de:** CALC-06 (auditoria define se SP vira lista própria) · **Etiquetas:** calculadora, fórmula

### CALC-04 · Quantidade de calcário a aplicar: profundidade de incorporação e superfície coberta — ✅ backend implementado em 2026-09-28 (tela na calculadora Instrumento)
**Por quê:** a NC dos manuais é para 0-20 cm em área total. Quem incorpora a 0-10 cm (plantio direto) ou aplica em faixa (perenes) precisa do ajuste, e hoje o sistema só multiplica por área.
**Critérios de aceite**
- [x] `QC = NC × (SC / 100) × (PF / 20)` — **sem** o `× 100/PRNT` que este card pedia: a NC daqui já vem corrigida pelo PRNT, e repeti-lo dava 25% a mais com PRNT 80. Confirmado na fonte oficial (Embrapa 2021, cap. 9, p. 170, onde a NC já vem dividida pelo PRNT). Nos dois métodos de calagem (V% e SMP); o de MG fica para o CALC-03.
- [x] Resposta mostra a NC de referência **e** a quantidade ajustada, com os fatores, e a fita traz o passo "QC = …".
- [x] Premissas atualizadas no `AgronomicMethod` de cada método.
- [x] Validação: profundidade entre 5 e 40 cm; superfície entre 1 e 100 %. O mínimo de 5 cm tem fonte (Embrapa 2021: calcário em superfície atinge 5-10 cm); o máximo e a faixa da superfície são guarda do sistema.
- [x] No SMP, profundidade menor que 20 cm avisa que o plantio direto consolidado segue a Tabela 5.3 (¼ da dose de pH 6,0, em superfície, até 5 t/ha), não a proporção.
**Achados da pesquisa:** (1) o fator do PRNT no SMP era arredondado antes da conta (6,3 t/ha com PRNT 138 dava 4,56 em vez de 4,57); (2) empates exatos da NBR 5891 saíam pelo lado errado em 0,24% das doses de calagem por dízima intermediária — ambos corrigidos, com teste de propriedade sobre ~168 mil combinações.
**Fonte:** Embrapa. Recomendações de calagem e adubação para abacaxi, acerola, banana, citros, mamão, mandioca, manga e maracujá. 2021, cap. 9, p. 170 (QC = NC × SC/100 × PF/20); mesma regra da 5ª Aproximação (CFSEMG 1999, cap. 8, PDF não acessível sem login); Manual RS/SC 2016, cap. 3 (0-30 cm = 1,5 × a dose) e Tabela 5.3 (plantio direto).
**Âncoras:** `LimingRequirementCalculator.java`, `SmpLimingCalculator.java`, DTOs de request em `api/dto/request/`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-05 · Gesso: método de Raij (argila em g/kg, correção até 40 cm) como alternativa à CT 32 — ✅ concluída em 2026-09-29 (backend e tela)
**Por quê:** fora do Cerrado o `SoilRegion` já avisa que a dose da CT 32 "pode não valer". Precisa existir a alternativa que o agrônomo de SP usa.
**Critérios de aceite**
- [x] `NG (kg/ha) = 6 × argila (g/kg)`; aceitar argila em % ou g/kg via `ClayUnit`.
- [x] ~~Request de gesso ganha `method`~~ → um endpoint por método (`/gypsum-boletim-100`), como na calagem de MG e no SMP; a resposta cita o método aplicado. O `/gypsum` atual não mudou.
- [x] ~~Critério de indicação igual nos dois métodos~~ → **corrigido pela fonte:** o Boletim 100 usa outros limites. O que é único é o formato da decisão (`SubsoilGypsumCriterion`); os limites são de cada manual.
- [x] Decisão de design registrada: cada calculadora de gesso é uma classe própria; sem interface comum porque nenhum consumidor escolhe o método em tempo de execução (cada um tem seu endpoint).
**Como ficou (conferido no Boletim 100, 2ª ed., 1996, item 6.4 e recomendações por cultura):**
- Indicação na camada de 20–40 cm: Ca abaixo de 4 mmolc/dm³ e/ou m% acima de 40% (texto geral e cana) ou de 50% (café, alfafa e leguminosas forrageiras do Grupo I) — resolve a dúvida "40 ou 50%" da CALC-06: os dois estão certos, por cultura.
- A ressalva "desde que o alumínio não seja muito elevado" não tem número no manual: vira premissa, sem regra inventada.
- `SoilRegion.gypsumMethod` (SP: Boletim 100; Cerrado e MG: CT 32; Sul: nenhum); cada método avisa fora da sua região; `GET /regions/{uf}` traz `gypsumMethod`; `GET /gypsum-boletim-100-crops` lista as culturas com o limite.
- Tela: a tecla Gesso escolhe o manual (grupo de rádio), abrindo no da região; argila, área e 20–40 cm compartilhados; ciclo só na CT 32, cultura só no Boletim 100. Conferido na stack real e gravado no histórico.
- A edição de 2022 do Boletim 100 é paga e não foi conferida (fica nas premissas do método).
**Fonte:** Raij, B. van. Gesso na agricultura (IAC, 2008); Boletim 100 (IAC).
**Âncoras:** `GypsumRequirementCalculator.java`, `GypsumRequirementDomainRequest.java`, `SoilRegion.AVISO_GESSO`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-06 · Auditoria das referências bibliográficas e das tabelas transcritas — ✅ feita em 2026-09-25
**Por quê:** o código citava o Manual RS/SC **2004 (10ª ed.)**, mas a vigente é a **11ª ed. (2016)**; SP estava mapeado no Cerrado. Dose com manual desatualizado é dose que o agrônomo não consegue defender.
**Critérios de aceite**
- [x] Tabela SMP conferida linha a linha contra o PDF oficial da ed. 2016 (Tabela 5.2, p. 70): **valores idênticos** aos da Tabela 6.2 de 2004. A conferência virou teste — as 28 linhas extraídas por `pdftotext` do PDF da SBCS-NRS, não digitadas do código.
- [x] Diferenças achadas e corrigidas: faltavam as linhas **7,0 e 7,1** (SMP 7,0 com pH 6,5 dava 0 em vez de 0,2 t/ha); SMP **< 4,4 lançava erro** quando o manual usa a linha "≤ 4,4".
- [x] SP virou `SoilRegion.SAO_PAULO`: calagem pela saturação por bases (como o Cerrado), mas recebe o aviso de gesso — o Boletim 100 usa outro critério e outra dose. Critério exato do Boletim 100 **não transcrito**: PDF primário inacessível e fontes secundárias divergentes (m% > 40 ou > 50%).
- [x] Fontes em `AgronomicMethod`: SMP passa a citar a 11ª ed. (2016); premissas corrigidas (a regra "V > 80%" era da ed. 2004; "pH 5,5 em plantio direto" confundia gatilho com alvo); V2 "70% no Sul/Sudeste" sem fonte substituído pelo que a CT 33 e o manual 2016 dizem. CT 33 (1996), CT 32 (2005), BPD 8 (2010) e Manual Embrapa (2017) conferidos nos PDFs e mantidos.
- [x] Achado extra: arredondamento inconsistente (HALF_UP em 4 calculadoras, HALF_EVEN na SMP) → regra única ABNT NBR 5891 (`AgronomicRounding`).
**Fonte:** Manual de calagem e adubação RS/SC, 11ª ed., SBCS-NRS, 2016; Sousa & Lobato, CT 33, 1996; Sousa, Lobato & Rein, CT 32, 2005; Embrapa BPD 8, 2010; Manual de Métodos Embrapa, 2017; ABNT NBR 5891.
**Âncoras:** `SmpLimingCalculator.java`, `AgronomicMethod.java`, `SoilRegion.java`, `AgronomicRounding.java`.
**Tamanho:** P (pesquisa) · **Depende de:** — · **Etiquetas:** pesquisa, dívida técnica

### CALC-07 · Identificadores em português na calculadora — ✅ feito em 2026-09-25
**Por quê:** `SmpLimingCalculator` e `SoilRegion` usavam `TABELA_6_2`, `criarTabela`, `doseTabelada`, `metodoDeCalagem`, `avisoDeMetodo`, `SUL`, `NAO_DEFINIDA`. Violava o gate de inglês técnico do projeto.
**Critérios de aceite**
- [x] Renomeados (`SMP_TABLE`, `buildTable`, `tabulatedDose`, `limingMethod`, `methodWarning`, `SOUTH`, `UNDEFINED`, `TargetPh.column`). `SoilRegion` não é serializado — a API expõe só o texto do aviso —, então sem quebra de contrato.
- [x] Nenhum teste mudou de resultado (93 verdes); commit separado das correções de comportamento.
**Âncoras:** `SmpLimingCalculator.java`, `SoilRegion.java`, `TargetPh.java`, `SoilRegionTest.java`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** dívida técnica

### CALC-08 · Calagem por matéria orgânica e Al trocável em solos pouco tamponados (RS/SC) — ✅ concluída em 2026-09-29 (backend e tela)
**Por quê:** o manual RS/SC 2016 (item 5.2.1, pp. 71–72) diz que em solos arenosos e/ou pobres em MO, "geralmente com índice SMP maior que 6,3", a tabela SMP pode subestimar a dose, e manda usar equações próprias. Hoje o sistema só **avisa** (`lowBufferWarning`); não calcula.
**Critérios de aceite**
- [x] `NC pH 5,5 = -0,653 + 0,480·MO + 1,937·Al`; `NC pH 6,0 = -0,516 + 0,805·MO + 2,435·Al`; `NC pH 6,5 = -0,122 + 1,193·MO + 2,713·Al` (t/ha, PRNT 100%, MO em %, Al em cmolc/dm³), corrigidas pelo PRNT.
- [x] Request da SMP ganha MO e Al opcionais; com SMP > 6,3 e os dois informados, a resposta traz as duas doses (tabela e equação) para o agrônomo decidir — o manual não manda substituir automaticamente sem saber a textura.
- [x] Resultado negativo vira zero (decisão nossa: o manual não fala, e calcário negativo não existe).
- [x] Teste com exemplo numérico calculado à mão a partir das equações do manual.
**Como ficou:** coeficientes conferidos no PDF oficial da SBCS-NRS (as equações estão na p. 72). Com SMP > 6,3, MO (%) e Al (na unidade do laudo), a resposta traz o bloco `lowBuffer` (NC da equação, dose pelo PRNT e pela aplicação, total) ao lado da tabela; os ajustes são os mesmos da tabela, como o manual manda. Oráculo: SMP 6,5, pH 6,0, MO 1,5, Al 0,4 → 1,6655 → 1,67 t/ha (tabela: 1,1). Tela: grupo "Solo pouco tamponado" na tecla SMP; o Al é o da amostra (o laudo preenche); a MO é digitada — a extração ainda não guarda a unidade da MO (EXT-07) e o laudo do Sul imprime em %, então preencher daria erro de 10×.
**Fonte:** CQFS-RS/SC. Manual de calagem e adubação para os Estados do RS e de SC. 11. ed., 2016, p. 71.
**Âncoras:** `SmpLimingCalculator.java`, `SmpLimingDomainRequest.java`, `SmpLimingRequest.java`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-09 · Alvo da calagem e ciclo do gesso preenchidos pela cultura do talhão — ✅ concluída em 2026-09-29 (backend e tela; conferida na stack real em 2026-09-30, talhão de soja em MG)
**Por quê:** o talhão já tem a cultura cadastrada, mas a calculadora abre com V2 em branco (desde a 3c, 28/09), pH 6,0 e "anual" fixos. O agrônomo redigita o que o sistema já sabe — e pode esquecer de trocar.
**Cuidado (pedido do Carlos em 2026-09-25):** só o **alvo** vem da cultura. O **PRNT é do calcário** (PN × RE / 100, garantia do rótulo/nota) e nunca é preenchido automaticamente — desde a auditoria o campo nem tem valor padrão.
**Critérios de aceite**
- [x] Tabela cultura → alvo **por região**, cada linha com fonte: RS/SC pelo pH de referência (Tabela 5.1, manual 2016 — conferida); Cerrado V2 50% **só para a soja** (a CT 33 só nomeia a soja — decisão do Carlos); SP pelo Boletim 100, 2. ed., 1996 (conferido no texto integral; a ed. 2022 é paga — decisão do Carlos: usar 1996 com a edição na fonte); MG pelo Quadro 8.1.
- [x] Cultura sem linha na tabela (ou região indefinida) → sem pré-preenchimento, com o motivo na tela. Nunca chutar.
- [x] Valor pré-preenchido é editável e mostra de onde veio ("pH 6,0 — soja, Tabela 5.1 do manual RS/SC").
- [x] Gesso: perene/anual pela cultura (café, citros, frutíferas = perene).
- [x] Teste com a tabela extraída do PDF como oráculo, como na SMP.
**Como ficou:** `GET /agro-calculations/crop-defaults?uf=&crop=` (`CropDefaultsResolver`, uma tabela por manual, código direto em vez de estratégia por região). A cultura é texto livre: `FieldCrop` reconhece 28 culturas sem acento/caixa/hífen, nunca por aproximação ("aveia" sozinha e "arroz" sozinho não casam: o manual separa branca/preta e sequeiro/irrigado). SP só com linhas sem condição (soja 60, feijão 70, café 50, cana 60, citros 70, algodão 70, arroz 50, cevada 70, aveia branca 70, preta 50, centeio 50, banana 60, tomate 80); milho e sorgo (70% ou 50% com MO > 50 g/dm³) e trigo (70% ou 60% em cultivares tolerantes) voltam com a regra; batata, amendoim, girassol, mandioca e fumo ficaram de fora porque o texto digitalizado embaralha as seções. RS/SC: arroz irrigado depende do sistema; mandioca, eucalipto e erva-mate "sem pH de referência"; algodão e café não constam. Gesso: ciclo da CT 32 (cana e mandioca, semiperenes, sem ciclo, com motivo) e cultura do Boletim 100. Tela: cada campo diz "Pela cultura do talhão (Soja): Manual RS/SC, 2016, Tabela 5.1.", avisa quando o agrônomo trocou e mostra o motivo sem valor; pH e ciclo deixaram de ter padrão fixo — sem cultura, viram pendência no visor.
**Âncoras:** `Field.currentCrop`, `instrumento/entradas.ts` (`entradasIniciais`), `PainelCalagem.tsx`, `PainelCalagemSmp.tsx`, `PainelGessagem.tsx` (o dialog de abas foi substituído pela página `/talhoes/:id/calculadora` em 28/09).
**Referência de mercado (2026-09-28):** o SoilTune oferece "alvo rápido por cultura" como lista opcional ao lado do pH-alvo. Superar: aqui o alvo vem da cultura já cadastrada no talhão, com a fonte e a tabela visíveis, e nunca toca no PRNT.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** calculadora, UX

### CALC-10 · Custo da correção: preço do produto → custo por hectare e do talhão — ✅ concluída em 2026-09-29 (backend e tela)
**Por quê:** o agrônomo entrega ao produtor quanto comprar **e quanto vai custar**. Referência de mercado (SoilTune, 2026-09-28) já mostra o custo; aqui ele sai do mesmo cálculo auditável.
**Critérios de aceite**
- [x] Entrada opcional: preço do calcário (R$/t) e do gesso (R$/t), frete opcional (R$/t); nunca pré-preenchidos (preço é do fornecedor, como o PRNT é do calcário).
- [x] Saída: custo por hectare e do talhão, a partir da dose **aplicada** já arredondada (a que se compra), com o passo na fita ("5,62 t/ha × R$ 180,00/t = R$ 1.011,60/ha").
- [x] Dinheiro em `BigDecimal` com 2 casas e NBR 5891, igual às doses; moeda formatada em pt-BR no frontend.
- [x] Sem preço informado, o cálculo continua igual e o passo de custo não aparece.
**Como ficou:** `price` opcional (preço e frete) nos cinco métodos com corretivo (V%, SMP, Al/Ca+Mg, gesso CT 32 e Boletim 100) e `cost` na resposta: preço posto = preço + frete; custo/ha = dose aplicada × preço posto; talhão = total comprado × preço posto; no calcário, também a **tonelada efetiva** = preço posto × 100 / PRNT (prática brasileira para comparar calcários — Gismonti; Aegro), aprovada pelo Carlos. Uma peça só (`CorrectionCosts`) para todos; `ProductPrice` guarda as regras (preço > 0, frete ≥ 0, frete sem preço recusado). Sem `Money` com moeda: uma moeda só, sem soma entre dinheiros. No SMP, o custo é o da dose da tabela (a da equação fica sem custo, por decisão). Tela: grupo "Custo da correção" no calcário e no gesso; visor com custo/ha, do talhão e tonelada efetiva. Conferido na stack real (R$ 920,00/ha no exemplo V% do manual com R$ 180 + 20).
**Âncoras:** `LimingSteps`, `LimingRequirementCalculator`, `SmpLimingCalculator`, `GypsumRequirementCalculator`; tela Instrumento.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, recomendação

### CALC-11 · Exportar a recomendação com a fita de cálculo (PDF para o produtor, CSV para planilha) — ✅ concluída em 2026-09-30 (backend e tela)
**Por quê:** o resultado vira recomendação assinada entregue ao produtor (PRODUCT.md). Referência de mercado (SoilTune exporta CSV) não leva a fonte junto; aqui a fita vai no documento.
**Critérios de aceite**
- [x] PDF com cabeçalho do talhão/fazenda/laudo de origem, entradas, resultado, **fita completa** (fórmula, substituição, fonte por passo), premissas do método e campo de assinatura/CREA do agrônomo.
- [x] CSV com as entradas e os resultados de cada cálculo salvo no histórico do talhão.
- [x] Gerado a partir do snapshot do histórico (o que foi calculado naquele dia), nunca recalculado na exportação.
- [x] Reaproveitar a geração de relatórios que o sistema já tem (módulo de relatórios).
**Como ficou:** decisões do Carlos (30/09): nome do login + linhas em branco para assinatura, nome e título, CREA nº/UF, ART e local e data (a Lei 5.194/1966, art. 14, exige título e registro no documento técnico; o sistema não guarda CREA); premissas e origem dos teores passam a ser gravadas no snapshot (cálculos antigos dizem "não registrado"); PDF gerado na hora, sem arquivar; CSV com uma linha por valor. O snapshot ganhou `assumptions` e `reportOrigin` (cópia do laudo, laboratório e camada; camada de outro talhão é recusada) e os POSTs do histórico aceitam `?soilAnalysisLayerId=`. `SoilCalculationDocument` (rótulos pt-BR na ordem do documento, escala gravada) sai pela `SoilCalculationExportFacade`; o `PdfPageWriter` foi extraído do `GerarPdf` com teste de caracterização antes e depois. Endpoints `GET /reports/soil-calculations/{id}/pdf` e `GET /reports/fields/{fieldId}/soil-calculations/csv` (";", vírgula decimal, UTF-8 com BOM, RFC 4180 e neutralização de CSV Injection pela OWASP). Tela: "Ver PDF" no visor por Blob (padrão de relatórios e laudos, pedido do Carlos), botão de baixar, "Exportar CSV", origem dos teores e **histórico paginado pelo servidor** (antes a tela só mostrava os 20 primeiros; pedido do Carlos). Achados na stack real: o título longo do PDF passava da margem, e o `getPagina` lia os totais fora do formato VIA_DTO do backend.
**Âncoras:** `SoilCalculation` (snapshot), módulo de relatórios; tela Instrumento.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** calculadora, relatório

### CALC-12 · Salvar o cálculo pelo índice SMP no histórico do talhão — ✅ corrigido em 2026-09-29
**Por quê:** o histórico grava índices, balanço, calagem por V% e gesso, mas **não o SMP** (sem endpoint em `SoilCalculationHistoryController`, sem método no `SaveSoilCalculationService`). No RS e em SC, que é justamente onde o SMP é o método oficial, o agrônomo não consegue guardar a recomendação. Achado em 2026-09-28, na construção da tela Instrumento.
**Critérios de aceite**
- [x] `POST /fields/{fieldId}/agro-calculations/liming-smp`, recalculando no servidor a partir da entrada (o cliente nunca envia o resultado), com a posse do talhão validada como nos demais.
- [x] Snapshot com a fita, a aplicação e os avisos (pouco tamponado, plantio direto).
- [x] Frontend: "Salvar no histórico" habilitado também na tecla SMP.
**Como ficou:** mesmo `persist` dos outros métodos (recalcula no servidor, confere a posse do talhão). Oráculo: Tabela 5.2 (2016), SMP 6,5 e pH 6,0 → 1,1 t/ha com o aviso de SMP > 6,3. No front, a prop `indisponivel` saiu (todo painel grava; `salvar` virou obrigatório) e o histórico resume o SMP em t/ha, com duas casas como o visor. Conferido na stack real e gravado no histórico.
**Âncoras:** `SaveSoilCalculationService`, `SoilCalculationHistoryController`, `AgronomicMethod.LIMING_SMP_INDEX`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, histórico, bug

---

## Lista 2 — Extração: qualidade da leitura

### EXT-01 · Reconferir m% por índice (hoje só SB, T e V%) — ✅ implementado em 2026-09-25
**Por quê:** `declaredAluminumSaturation` era lido do laudo e ignorado na reconferência. Al errado passava despercebido — e Al é o que decide gesso.
**Critérios de aceite**
- [x] Reconferência inclui m% (`100 × Al / t`, Manual Embrapa 2017, cap. 7) quando Al e m% declarado existem.
- [x] Divergência **por índice** (`SUM_OF_BASES`, `TOTAL_CEC`, `BASE_SATURATION`, `ALUMINUM_SATURATION`) numa coluna jsonb `index_checks`, com calculado, declarado, divergência e status.
- [x] `maxDivergencePct` continua existindo e passa a ser derivado do detalhe.
- [x] Teste: laudo com Al lido da coluna vizinha marca `DIVERGENT` só no m%.
- [x] Tela: o seletor de laudo lista cada índice suspeito por camada, com recalculado × impresso e a coluna a reler.
**Regra do m% (decisão registrada):** 5% relativo, como SB/T/V%, dava falso alarme em laudo real e correto (UNISC: Al impresso 0,1 → m% 0,58 contra 0,7, 17% relativo). A tolerância do m% é `max(5% do impresso, arredondamento propagado)`, com o limite `100·(SB·0,05 + Al·n·0,05)/t² + 0,5 pp` (primeira ordem, pior caso — JCGM 100:2008 §5). Separa, nos laudos reais do banco, leitura correta (≤ 0,12 pp) de Al trocado de coluna (≥ 2,7 pp).
**Fora do escopo, de propósito:** o título falava em "CTC efetiva", mas o contrato da IA não captura t declarado (`ExtractedLayer` não tem o campo). Incluí-lo muda o schema da saída estruturada — é o EXT-07, que depende do EXT-04 para medir regressão. O m% já exercita `t = SB + Al` indiretamente.
**Âncoras:** `domain/service/LayerReconciler.java`, `domain/model/IndexCheck.java`, `SoilAnalysisLayerJpaEntity.indexChecks`, `ExtractSoilAnalysisService`; no front, `SeletorAnaliseExtraida.tsx`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** extração, qualidade

### EXT-02 · Faixas de sanidade por atributo (pega erro de unidade e troca de coluna) — ✅ implementado em 2026-09-25
**Por quê:** a reconferência só funciona quando o laudo imprime SB/T/V%. Sem eles, um K lido em mg/dm³ como cmolc (391× maior) entra sem alarme.
**Critérios de aceite**
- [x] Tabela de faixas plausíveis por atributo na unidade canônica, como constantes de domínio com fonte (`PlausibleRange`).
- [x] Valor fora da faixa marca a camada com `ConsistencyStatus.OUT_OF_RANGE` e lista os campos suspeitos (coluna jsonb `out_of_range_values`). Na camada vale o mais grave: OUT_OF_RANGE > DIVERGENT > OK > NOT_POSSIBLE.
- [x] Faixa **não bloqueia** a gravação — só marca; quem decide é o agrônomo.
- [x] Heurística de unidade generalizada: acima do máximo, relê o número impresso nas unidades menores (cmolc → mmolc → mg; % → g/kg) e sugere as que o trazem para a faixa. K 117 lido em cmolc sugere só mg/dm³; K 4,5 sugere mmolc/dm³ ou mg/dm³.
- [x] Tela: o seletor de laudo lista cada valor fora da faixa por camada, com o limite e a unidade provável, antes da divergência de índices e no mesmo aviso.
**Faixas finais (mudaram em relação à sugestão do card, pela pesquisa):** o limite fica além dos maiores valores publicados de solos brasileiros reais, porque a faixa serve para pegar erro de leitura, não para classificar fertilidade.
| Atributo | Faixa | Evidência |
|---|---|---|
| pH água | 3,0–10,0 (card: 9,0) | Soil Survey Manual (USDA): classe "very strongly alkaline" > 9,0 existe em solo sódico |
| SMP | 3,0–7,5 | Solução tampão SMP a pH 7,5 (Manual RS/SC 2016, cap. 5) |
| Ca | ≤ 40 (card: 30) | Organossolos até 32,7 (Galvão e Vahl, 1996, em Ebeling et al., RBCS 2011) |
| Mg | ≤ 20 (card: 15) | Máximos de 9,2 (Ebeling et al., 2011) e 8,5 (Várzeas de Sousa, RBCS) |
| K | ≤ 3 | Card; maiores publicados 1,3 e 0,95 |
| Na | ≤ 20 (card: sem faixa) | Várzeas de Sousa (PB): Na 15,8 e PST 75 |
| Al | ≤ 15 (card: 10) | Solos do Acre: até 13,7 no horizonte B |
| H+Al | ≤ 30 | Card; Organossolos (57,5) ficam marcados como atípicos, de propósito |
| Argila | 0–100 % | Definição |
| MO | ≤ 138 g/dm³ (card: 150) | SiBCS: C ≥ 80 g/kg é material orgânico; 80 × 1,724 ≈ 138 |
| V% e m% impressos | 0–100 | Definição |
**Limite conhecido:** erro de 10× (mmolc lido como cmolc) só é pego quando o valor verdadeiro já é alto (Ca > 4, Mg > 2, K > 0,3); abaixo disso a faixa não enxerga e fica para a reconferência do EXT-01, quando o laudo imprime os índices. MO não tem unidade no contrato da extração (EXT-07).
**Banco:** `consistency_status` passou a usar `ConsistencyStatusConverter` (sem CHECK). Constraint derrubada no dev local em 2026-09-25; em cada outro banco rodar `ALTER TABLE soil_analysis_layers DROP CONSTRAINT soil_analysis_layers_consistency_status_check;` antes do deploy.
**Âncoras:** `domain/enums/PlausibleRange.java`, `domain/service/LayerRangeChecker.java`, `domain/model/OutOfRangeValue.java`, `ConsistencyStatusConverter`, `ExtractSoilAnalysisService`; no front, `SeletorAnaliseExtraida.tsx`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** extração, qualidade

### EXT-03 · Validação de schema com retry na chamada ao modelo — ✅ implementado em 2026-09-28
**Por quê:** JSON malformado ou campo fora do contrato caía no `catch` do adapter, ia direto ao fallback de imagens (uma leitura inteira nova) e depois virava `FAILED`.
**Critérios de aceite**
- [x] O advisor existe no 1.1.3 (`spring-ai-client-chat`), mas só com `builder().outputType(...)`; o atalho `.entity(X.class, spec -> spec.validateSchema())` da documentação atual **não existe** na 1.1.3.
- [x] Retentativa com o limite do card (2, ou seja, até 3 chamadas) no adapter, nos caminhos de PDF e de imagens — **com advisor próprio** (`SoilReportOutputValidationAdvisor`), ver decisão abaixo.
- [x] Log com tentativa atual/total e motivo (`tentativa=2/3 motivo=...`), e aviso quando esgota.
- [x] Teste do adapter: resposta inválida → segunda tentativa no próprio PDF → sucesso, sem gerar imagens. Os testes usam `ChatClient` real sobre um modelo roteirizado (`ScriptedChatModel`), sem mock da API fluente.
**Decisão (com evidência):** o `StructuredOutputValidationAdvisor` da biblioteca foi descartado. Uma sonda com `ChatClient` real mostrou que (1) o schema gerado pelo `JsonSchemaGenerator` trata campo anulável como obrigatório e não-nulo ("null encontrado, number esperado") e (2) a validação faz `readTree` no texto cru, sem tirar o bloco ```` ```json ````. Um laudo **correto** com Na, SMP ou índices nulos custava 3 chamadas com o PDF inteiro, e o builder da 1.1.3 não aceita schema próprio. O advisor próprio usa o mesmo laço, mas valida com o `BeanOutputConverter` que o `.entity()` usa: inválido é exatamente o que faria a leitura falhar (JSON malformado, tipo errado, unidade fora do enum), mais `layers` ausente. Erro da API continua indo direto ao fallback de imagens, sem retentativa.
**Custo no pior caso:** 3 chamadas no PDF + 3 nas imagens. No caminho feliz, nada muda (1 chamada).
**Alternativa registrada:** o structured output nativo da Anthropic (`AnthropicChatOptions.outputSchema` / `ENABLE_NATIVE_STRUCTURED_OUTPUT`, presente na 1.1.3) restringe a geração ao schema e dispensaria a retentativa, mas muda o contrato da chamada (schema estrito, `additionalProperties: false` em cada objeto). Avaliar junto do EXT-07, que já vai mexer no contrato, medindo com o dataset do EXT-04.
**Tela:** sem parte visível. A falha que sobra continua aparecendo como hoje (`FAILED`, com a opção de reprocessar).
**Fonte:** código-fonte do Spring AI 1.1.3 (`StructuredOutputValidationAdvisor`, `BeanOutputConverter`, `UserMessage.mutate`) e docs via Context7 — ChatClient › Structured output; Advisors › StructuredOutputValidationAdvisor.
**Âncoras:** `infrastructure/extraction/SoilReportOutputValidationAdvisor.java`, `SpringAiSoilReportExtractionAdapter.java`; `AiConfig.ocrAgent` fica intocado (compartilhado com o `OcrWorker`).
**Tamanho:** P · **Depende de:** — · **Etiquetas:** extração, qualidade, spring-ai

### EXT-04 · Dataset-ouro de laudos e teste de acurácia campo a campo — ✅ feito em 2026-09-30 com 3 casos (gabarito conferido pelo Carlos em 2026-09-30)
**Por quê:** sem oráculo, cada mudança de prompt ou de modelo é um chute. A prática de 2026 para extração é comparar contra ground truth curado por humano.
**Critérios de aceite**
- [ ] 8-12 laudos reais anonimizados cobrindo: SP em mmolc/dm³ + P resina + pH CaCl2; Cerrado em cmolc/dm³ + Mehlich-1; RS/SC com índice SMP; laudo por **amostra numerada** (sem profundidade); laudo escaneado (imagem); laudo com 2+ páginas.
- [ ] Para cada laudo, JSON esperado (`ExtractedSoilReport`) revisado por pessoa.
- [ ] Teste de integração **marcado** (`@Tag("llm")`, fora do build padrão — custa API) que roda a extração real e mede: acurácia por campo, exato para unidade/profundidade e tolerância de 1 % para valores.
- [ ] Relatório de acurácia gravado em `target/` e resumido no log; meta inicial ≥ 95 % nos cátions e 100 % nas unidades.
- [ ] Regra registrada: nenhuma mudança de prompt/modelo entra sem rodar este teste.
**Âncoras:** `src/test/.../soilanalysis/infrastructure/extraction/`, `src/test/resources/soil-reports/` (novo).
**Tamanho:** G · **Depende de:** laudos cedidos (Carlos/Yuri/Guilherme) · **Etiquetas:** extração, qualidade, teste

**Feito (30/09):** decisão do Carlos de começar com os laudos do sistema: UNISC real (RS, 5 amostras, 2 páginas, redigido com remoção do texto pessoal), AGROLAB de teste (Cerrado) e o AGROLAB escaneado. `src/test/resources/soil-reports/` (README com a regra e a anonimização), comparador `ExtractionAccuracy`, teste `SoilReportExtractionAccuracyTest` com `@Tag("llm")` fora do build padrão. Linha de base com claude-sonnet-4-6: PDFs digitais 100 %; escaneado 84 % (K lido como 9,4 mmolc em vez de 94 mg, argila 42 em vez de 420, T trocado por t) — metas não atingidas por causa do escaneado, alvo da EXT-06. Faltam laudos de SP em mmolc e de outros layouts.

### EXT-05 · Rastreabilidade: de que página e coluna veio cada valor — ✅ fase 1 concluída em 2026-09-30 (backend e tela); fase 2 descartada pelo spike
**Por quê:** é o argumento de auditoria do TCC (já anotado no plano anterior como evolução). Spring AI 1.1 expõe a **Citations API** da Anthropic com documento PDF: cada valor pode apontar o trecho e a localização de onde foi lido.
**Critérios de aceite — fase 1 (KISS)**
- [ ] `ExtractedLayer` ganha `pageNumber` e `sourceRowLabel` (texto da linha como impresso); prompt exige os dois.
- [ ] Persistir em `soil_analysis_layers` e expor em `SoilAnalysisLayerResponse`.
**Critérios de aceite — fase 2 (Citations)**
- [ ] Spike de 1 dia: enviar o PDF como `AnthropicCitationDocument` (`citationsEnabled(true)`) e verificar se as citações chegam junto da saída estruturada (`.entity`) ou só em texto livre; registrar resultado.
- [ ] Se viável, gravar `citedText` + `locationDescription` por camada em `raw_extraction`.
**Fonte:** docs Spring AI — Anthropic Chat › Citations (PDF suportado em Claude 4).
**Âncoras:** `SpringAiSoilReportExtractionAdapter.java`, `ExtractedLayer.java`, `SoilAnalysisLayer.java`.
**Tamanho:** M (fase 1) + spike · **Depende de:** EXT-04 para medir se a citação não piora a acurácia · **Etiquetas:** extração, rastreabilidade, spring-ai

**Feito (30/09):** fase 1 com o prompt `soil-report-extraction-v3.st`: cada camada grava `page_number` e `source_row_label` (até 200 caracteres), expostos em `SoilAnalysisLayerResponse`; a revisão mostra "No PDF: Página 1, linha "0-20 cm"" sob a camada. O comparador da EXT-04 pontua a página; medido com o v3: 100 % em todos os grupos e nos 3 laudos. Conferido na stack real relendo o laudo 15. **Spike da fase 2:** a Anthropic recusa citations junto de saída estruturada (erro 400), e em texto livre o JSON volta picado em blocos citados; só funcionaria com uma segunda chamada só para citar, o que dobra o custo. Descartada; a página e o rótulo da linha cobrem a auditoria.

### EXT-06 · Prompt versionado, confirmação de cabeçalho e exemplos por layout de laboratório — ✅ concluída em 2026-09-30 (backend)
**Por quê:** o erro típico do modelo é deslocar coluna (ler Mg na posição do Ca). Pedir que ele **liste os cabeçalhos que enxergou** antes dos valores reduz isso; versionar o prompt permite correlacionar acurácia com mudança.
**Critérios de aceite**
- [ ] `ExtractedSoilReport` ganha `columnHeaders` (lista de cabeçalhos lidos, na ordem) e `promptVersion`.
- [ ] `soil_analyses.prompt_version` gravado junto de `extraction_model`.
- [ ] Prompt sai da constante Java para `src/main/resources/prompts/soil-report-extraction-v2.st` (padrão de `PromptTemplate` do Spring AI), com changelog no topo.
- [ ] 2-3 exemplos few-shot curtos (SP mmolc, Cerrado cmolc, RS/SC SMP) — medir com EXT-04 antes e depois; manter só se melhorar.
**Âncoras:** `src/main/resources/prompts/soil-report-extraction-v*.st`, `SoilReportExtractionPrompt`, `SoilAnalysis`, `ExtractSoilAnalysisService` (a constante `SpringAiSoilReportExtractionAdapter.PROMPT` saiu).
**Tamanho:** M · **Depende de:** EXT-04 · **Etiquetas:** extração, qualidade

**Feito (30/09):** prompt em `soil-report-extraction-v2.st` com changelog no topo (o carregador tira o cabeçalho e recusa chaves, porque o `ChatClient` trata o texto como template); `columnHeaders` e `promptVersion` em `ExtractedSoilReport`; `soil_analyses.prompt_version` gravado. Três exemplos curtos (SP, Cerrado, RS/SC) com números diferentes dos do dataset-ouro. Medido na EXT-04: o escaneado passou de 84,6 % para 100 % e todos os grupos bateram a meta, então os exemplos ficaram. Sem tela: a versão é dado de auditoria.

---

## Lista 3 — Extração: cobertura do laudo e fluxo de revisão

### EXT-07 · Ampliar o contrato do laudo: pH CaCl2, P e K com método, MO com unidade, S, micronutrientes e textura — ✅ feito em 2026-09-30 (backend e tela)
**Por quê:** laudo de SP traz pH CaCl2 e P resina; MG traz MO em dag/kg; quase todos trazem S, B, Cu, Fe, Mn, Zn, areia e silte. Hoje tudo isso é descartado (só sobrevive no `raw_extraction`), e sem P por método nenhuma interpretação de classe é possível.
**Critérios de aceite**
- [ ] `ExtractedLayer` ganha: `phCacl2`, `phosphorus` como `ExtractedNutrient(value, unit, method)` com `PhosphorusMethod {RESIN, MEHLICH_1, MEHLICH_3, BRAY_1, UNKNOWN}`, `potassiumMethod` (mesmo enum), `organicMatter` como `ExtractedOrganicMatter(value, unit)` com `OrganicMatterUnit {G_DM3, G_KG, PERCENT, DAG_KG}`, `sulfur`, `boron`, `copper`, `iron`, `manganese`, `zinc` (mg/dm³), `sandPercent`, `siltPercent`.
- [ ] Normalização para unidade canônica na fronteira (MO → g/dm³; textura → %), com conversão explícita e testada — mesmo padrão de `CationConcentrationConverter`.
- [ ] Colunas novas em `soil_analysis_layers` (Hibernate `ddl-auto=update`; conferir tipos `NUMERIC`).
- [ ] Prompt: "nunca inventar método; se o laudo não diz o extrator, `UNKNOWN`".
- [ ] `SoilAnalysisLayerResponse` expõe os campos novos (aditivo).
- [ ] Reconferência de textura: areia + silte + argila entre 98 e 102 % quando os três existem.
**Âncoras:** `ExtractedLayer.java`, `ExtractedValue.java`, `SoilAnalysisLayer.java`, `SoilAnalysisLayerJpaEntity.java`, `ExtractSoilAnalysisService.converterCamada()`, `SoilAnalysisApiMapper`.
**Tamanho:** G · **Depende de:** EXT-04 (para medir regressão) · **Etiquetas:** extração, contrato

**Feito (30/09):** campos no fim do `ExtractedLayer` (sem mudar os que a revisão e a calculadora usam): `phosphorusMethod`, `potassiumMethod` (`NutrientExtractor`: RESIN, MEHLICH_1, MEHLICH_3, BRAY_1, OTHER, UNKNOWN), `organicMatterUnit`, `phCacl2`, S, B, Cu, Fe, Mn, Zn, areia e silte; colunas com conversor, sem CHECK; textura reconferida (98-102 %) como faixa plausível. Decisões do Carlos: MO como impressa + unidade (sem converter massa em volume; Boletim 100 item 3.2: 1 % = 10 g/dm³ só vale entre unidades de volume); micro fora de mg/dm³ fica nulo; campos novos só leitura na revisão. `OTHER` entrou porque a UNISC diz o extrator do K (NH4Cl) fora da lista. A revisão deixou de afirmar g/dm³ para a MO de qualquer laudo. Teste real (dataset-ouro): PDFs digitais 100 % com os campos novos; escaneado 84,6 % (agora também troca pH em água por pH CaCl2) — alvo da EXT-06.

### EXT-08 · Revisão humana das camadas (produzir o estado `REVIEWED`) — ✅ implementado em 2026-09-29
**Por quê:** o enum `ExtractionStatus.REVIEWED` existe, a reconferência marca `DIVERGENT`, mas não há como o agrônomo corrigir um valor. A leitura automática sem correção é só um rascunho.
**Critérios de aceite**
- [x] `PATCH /api/v1/soil-analyses/{id}/layers/{layerId}` aceita os teores editáveis; validação de posse do talhão (multi-tenant) igual aos demais endpoints.
- [x] Ao salvar, recalcular a reconferência e as faixas de sanidade da camada; `soil_analyses.extraction_status = REVIEWED`, `reviewed_by`, `reviewed_at`.
- [x] Original preservado: `raw_extraction` não muda; `soil_analysis_layers` ganha `edited_fields` (JSONB com campo → valor original).
- [x] Reprocessar (`POST /extract`) sobre laudo `REVIEWED` exige confirmação explícita (`?force=true`) para não apagar a revisão.
- [x] Testes de serviço: edição válida, edição em talhão de outro usuário (403), reprocessamento sem force (409).
**Como ficou:**
- Posse: outro usuário recebe **404**, não 403 — o mesmo padrão da SEC-01, sem revelar que o laudo existe.
- Unidade do laudo (decisão do Carlos, 2026-09-28): a camada guarda `readings` (cada teor como impresso: número e unidade) e `original_readings` (o que a IA leu nos campos corrigidos). O PATCH aceita `units`; a conversão é do backend (`LayerReadingConverter` → `CationConcentrationConverter`), sem reconverter para exibir.
- Tela `/talhoes/:id/laudos/:laudoId/revisar`: PDF ao lado no desktop, "Ver o PDF" e seletor de amostra no celular; coluna Leitura na lista do talhão; a calculadora aceita laudo `REVIEWED`.
- Achado no teste real: reprocessar um laudo já lido sempre falhava (remove sem transação e, com ela, colisão na chave (laudo, linha) pela ordem de flush). Corrigido com o `SoilAnalysisExtractionWriter` (transação só na gravação, flush após o delete).
- Fora do escopo: botão "Ler de novo com a IA" na tela (reprocessamento é assíncrono; fica para quando houver acompanhamento do estado).
**Âncoras:** `SoilAnalysisController`, `ExtractSoilAnalysisService`, `SoilAnalysisLayerPersistenceAdapter`, `ExtractionStatus`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** extração, fluxo, API

### EXT-09 · Laudo com várias amostras → vínculo amostra ↔ talhão — ✅ concluída em 2026-09-30 (backend e tela)
**Por quê:** laboratório entrega um PDF com 10 amostras de 10 talhões. Hoje o upload é por talhão e o laudo inteiro fica preso a um só.
**Critérios de aceite**
- [x] ~~Upload no nível da fazenda (`POST /farms/{farmId}/soil-analyses`)~~ **Decisão do Carlos (30/09):** o upload continua pelo talhão, porque posse, ciclo e acesso ao PDF dependem dele. Cada amostra (`sampleLabel`) ganha o seu talhão na revisão.
- [x] Endpoint de vínculo `PUT /soil-analyses/{id}/layers/{layerId}/field`.
- [x] Lista por talhão passa a considerar camadas vinculadas, não só o laudo inteiro.
**Como ficou:** a ligação só aceita talhão da mesma fazenda do laudo, conferida a posse dos dois; `fieldId` nulo desliga. A camada que o laudo não imprime é informada na ligação (decisão do Carlos; 0–20 cm libera a calagem); a impressa pelo laboratório nunca é trocada, e desligar limpa a profundidade que veio da ligação. A lista do talhão traz os laudos do ciclo e os com amostra ligada a ele, numa consulta só. Reler o laudo mantém as ligações pela identificação da amostra.

Cálculo e diagnóstico seguem o talhão da amostra:
- salvar com a camada de outro talhão continua recusado;
- o diagnóstico gera cada amostra ligada no talhão dela, e cada amostra sem ligação vira uma pendência;
- na calculadora, o laudo de várias amostras só oferece as amostras deste talhão e, sem nenhuma, diz como ligar.

Tela: "De qual talhão é esta amostra?" na revisão, com o rótulo "122913/19, 0–20 cm". Conferido na stack real com o laudo UNISC de 5 amostras: 1 amostra ligada gerou 3 cálculos e as 4 sem ligação viraram 4 pendências.
**Âncoras:** `UploadSoilAnalysisService`, `SoilAnalysisLayer.sampleLabel`, `ListSoilAnalysesService`.
**Tamanho:** G · **Depende de:** EXT-08 · **Etiquetas:** extração, fluxo, backlog

### EXT-10 · Métricas de qualidade da extração por laboratório e por modelo — ✅ concluída em 2026-09-29 (backend; sem tela, por decisão)
**Por quê:** para saber se um laboratório específico quebra a leitura (layout novo) antes do usuário reclamar.
**Critérios de aceite**
- [x] Micrometer: contador de extrações por `status` × `labName` × `extractionModel`; histograma de latência; taxa de `DIVERGENT`/`OUT_OF_RANGE`.
- [x] Tokens de entrada/saída por extração no log (custo).
- [x] Alerta simples (log WARN) quando a taxa de divergência de um laboratório passa de 20 % em 20 extrações.
**Como ficou:** `soil.extraction {status, lab, model}`, `soil.extraction.duration {status, model}` e `soil.extraction.layers {lab, model, consistency}`; tokens por leitura no log (a métrica `gen_ai.client.token.usage` do Spring AI já cobre retentativas). Alerta pela `LabDivergenceWindow` (domínio): > 20% das últimas 20 extrações com alguma camada DIVERGENT ou OUT_OF_RANGE, janela consultada no banco (sobrevive a reinício). Tag `lab` normalizada e travada em 50 valores (o nome vem do laudo, lido pela IA — risco de cardinalidade, doc do Micrometer). `/actuator/metrics` exposto com login. Limitação: a janela compara o nome do laboratório exato; grafias diferentes do mesmo laboratório ficam separadas até a normalização do cabeçalho (EXT-06). Verificado na stack real reprocessando um laudo.
**Âncoras:** `ExtractSoilAnalysisService`, `SpringAiSoilReportExtractionAdapter`.
**Tamanho:** P · **Depende de:** EXT-01, EXT-02 · **Etiquetas:** extração, observabilidade

---

## Lista 4 — Integração calculadora ↔ laudo (depois das listas 1-3)

### INT-01 · Classes de interpretação (baixo / médio / alto) por manual regional — ✅ concluída em 2026-09-30 (Ca, Mg, K, V%, m%, P, MO, S e micronutrientes; backend e tela)
**Por quê:** número sem classe não orienta. "P = 8 mg/dm³" é baixo em resina (SP) e médio em Mehlich-1 no Cerrado argiloso — a classe depende do método e da textura.
**Critérios de aceite**
- [ ] Tabelas de classes para P (por método e argila), K, Ca, Mg, MO, V%, m%, S, B, Cu, Fe, Mn, Zn — uma por `SoilRegion`, transcritas na íntegra com fonte (Cerrado: Sousa & Lobato 2004; SP: Boletim 100 ed. 2022; RS/SC: Manual 2016; MG: 5ª Aproximação).
- [ ] Domínio: `SoilInterpretation` recebe camada + região e devolve classe por atributo; sem tabela para a região → `NOT_AVAILABLE`, nunca chute.
- [ ] Endpoint `GET /soil-analyses/{id}/layers/{layerId}/interpretation`.
- [ ] Testes com os exemplos das tabelas.
**Âncoras:** `SoilRegion`, `SoilAnalysisLayer`, novo `agrocalculator/domain/service/SoilInterpretationService`.
**Tamanho:** G · **Depende de:** EXT-07, CALC-06 · **Etiquetas:** calculadora, interpretação

**Feito (parcial, 30/09):** tabelas lidas na página de cada manual — Cerrado (Sousa & Lobato 2004, Anexo 6, Tabelas 3, 4, 5, 9 e 12), MG (5ª Aproximação, Quadros 5.2 e 5.3), SP (Boletim 100, **2ª ed. 1996**, Quadros 4.1 a 4.3) e RS/SC (Manual 2016, Tabelas 6.7 a 6.11 e Anexo 2). Uma estratégia por região em `domain/service/interpretation`; `GET /soil-analyses/{id}/layers/{layerId}/interpretation`; tela na revisão da camada (`ClassesDaCamada`).
Decisões do Carlos: SP pela edição de 1996 (a de 2022 não está aberta para conferir; a mesma edição da CALC-09); K classificado pelo extrator padrão da região com a premissa escrita até a EXT-07 dizer o método; atributo que o manual não classifica (m% em SP e no RS/SC, V% no RS/SC) sai sem classe com o motivo; camada sem profundidade lida como 0-20 cm, com premissa. Algodão e café, fora do Anexo 2 do RS/SC, ficam sem classe de K — não se presume o Grupo 3. O K usa o número impresso quando o laudo já o traz na unidade da tabela.
Cada resposta cita o manual pelo nome completo (título, edição, editores, editora e ano), pedido do Carlos. Conferido na stack real em 30/09 (laudo AGROLAB, fazenda em MG): 0-20 cm com Ca 1,95 Médio, Mg 0,74 Médio, K 94 mg Bom, V% 33,6 Baixo e m% 9,6 Muito baixo pelos Quadros 5.2 e 5.3; 20-40 cm sem classe, com o motivo uma vez; celular sem rolagem lateral.
**Resto (30/09, depois da EXT-07):** P pelo extrator registrado (sem extrator, sem classe) e pela argila; MO na unidade de cada tabela (massa × volume com premissa de densidade); S e micros com o extrator padrão como premissa. Cerrado: Tabelas 1, 6, 8, 10 e 11 (P de sequeiro com premissa; S pela média 0-20/20-40). MG: Quadros 5.2, 5.3 (pela argila) e 5.5; S sem classe (depende do P-rem). SP: Quadros 4.1 (P resina por grupo de cultura), 4.3 e 4.4 (DTPA); MO sem classe (o Boletim não classifica). RS/SC: Tabelas 6.1 a 6.6 (Mehlich-3 convertido pela equação do manual), 6.11 (crítico de S dobrado para leguminosas, brássicas e arroz irrigado) e 6.12. O K passou a usar o extrator registrado: o NH4Cl da UNISC fica sem classe.

### INT-02 · Diagnóstico automático do talhão após a extração — ✅ concluída em 2026-09-30 (backend e tela)
**Por quê:** hoje o usuário precisa abrir a calculadora e escolher cada cálculo. Se a camada 0-20 está lida e consistente, os índices, o balanço de cátions e a calagem sugerida podem nascer prontos.
**Critérios de aceite**
- [x] Listener pós-extração (`SoilAnalysisExtractedEvent`, novo) gera `SoilCalculation` de índices e balanço para cada camada `OK`; calagem só para 0-20 cm com V2 padrão da região; gesso só se houver camada 20-40.
- [x] Camada `DIVERGENT`/`OUT_OF_RANGE` **não** gera cálculo — gera pendência de revisão.
- [x] `SoilCalculation` ganha `soilAnalysisLayerId` (origem) e `generatedAutomatically = true`.
- [x] Idempotente: reprocessar a extração substitui os cálculos automáticos daquele laudo, sem tocar nos manuais.
**Como ficou:** decisões do Carlos (30/09):
- calagem como NC do manual a PRNT 100% (o PRNT nunca é presumido);
- alvo e ciclo pela cultura do talhão (CALC-09), no lugar de um V2 fixo por região;
- camada NOT_POSSIBLE gera, marcada na origem "teores não conferidos pelos índices do laudo";
- laudo com várias amostras sem profundidade não gera nada e espera a EXT-09;
- automático e também manual (botão "Gerar diagnóstico" no laudo), pedido do Carlos.

O evento leva o dono do upload ou do reprocessamento, e o diagnóstico passa pelas mesmas checagens de posse de uma requisição, sem leitura "de sistema". Os salvamentos recebem uma `CalculationOrigin` (camada mais automático ou manual). A troca dos automáticos usa a coluna indexada `soil_analysis_id`. O SMP vale no RS/SC, o V% (com Ve em MG) nas demais regiões, e o gesso segue a CT 32 ou o Boletim 100 conforme a região, com o m% da própria camada de 20–40 cm.

Conferido na stack real com o laudo do Cerrado no talhão de soja em MG:
- 6 cálculos gerados: calagem de 1,43 t/ha (= 1,4348 à mão) e gesso de 2.225 kg/ha (= 50 × 44,5);
- gerar de novo mantém 6 automáticos e os 11 manuais intactos.

Limite conhecido: dois diagnósticos simultâneos do mesmo laudo (o automático e o botão no mesmo segundo) podem duplicar. A tela dispara uma vez por abertura, e gerar de novo corrige a duplicação.
**Âncoras:** `SoilAnalysisUploadedListener` (padrão de evento a copiar), `SaveSoilCalculationService`, `SoilCalculation`.
**Tamanho:** M · **Depende de:** CALC-01, EXT-01, EXT-02 · **Etiquetas:** integração, evento

### INT-03 · Recomendação de adubação NPK por cultura (soja e milho primeiro) — ✅ concluída em 2026-09-30 (backend e tela)
**Por quê:** é o que o produtor quer no fim; mas depende de classe de P/K por método (INT-01) e de tabela por cultura e expectativa de produtividade.
**Critérios de aceite**
- [ ] Só soja e milho, só Cerrado (Sousa & Lobato 2004) na primeira versão; demais culturas/regiões → `NOT_AVAILABLE`.
- [ ] Entrada: classe de P e K (INT-01), produtividade esperada, sistema (plantio direto/convencional).
- [ ] Saída: kg/ha de P₂O₅ e K₂O com fonte e premissas; conversão para produto comercial fica para o frontend.
- [ ] N para soja = 0 (FBN) com premissa explícita; N para milho pela tabela do manual, sem estimar N pela MO.
**Referência de mercado (2026-09-28):** o AdubaTec (Embrapa Mandioca e Fruticultura, 2021) recomenda NPK a partir da análise, sistema de cultivo e produtividade esperada, para mandioca e fruteiras. Superar: fita de cálculo com a tabela do manual em cada passo e o laudo lido automaticamente, como no resto da calculadora.
**Tamanho:** G · **Depende de:** INT-01 · **Etiquetas:** calculadora, fórmula, backlog

**Feito (30/09):** decisões do Carlos: as 4 regiões, soja e milho, N do milho pelas tabelas. RS/SC 6.1.14 e 6.1.18 (por classe e cultivo depois da análise, acréscimo por tonelada; N do milho pela MO e cultura antecedente); Cerrado Tabelas 5, 8, 10 e 11 (corretiva + manutenção proporcional aos exemplos do livro; N do milho = (RNC − SNS) × 1,33, oráculo p.143: 80 kg/ha); MG 18.4.13.1 e 18.4.15 (muito baixa = 1,25 × baixa pelo cap. 5; muito boa sem dose, só reposição); SP Boletim 100 13.7 e 19.12. O N do milho em SP ficou sem dose: as duas cópias legíveis do Boletim divergem nesses números e o impresso não foi conferido. `POST /soil-analyses/{id}/layers/{layerId}/fertilization`; tela "Adubação recomendada" na revisão da camada de superfície. Conferido na stack real (AGROLAB, MG, soja 3 t/ha): P2O5 80, K2O 40.

---

## Sugestão de ordem (3 sprints + backlog)

| Sprint | Cards | Motivo |
|---|---|---|
| 1 — ganhos rápidos, sem mudar contrato | CALC-01, CALC-02, EXT-01, EXT-02, EXT-03, CALC-06 | Valor alto, risco baixo, tudo cabe no `SoilSample`/`ExtractedLayer` atuais |
| 2 — contrato e fluxo | EXT-04, EXT-07, EXT-08, CALC-04, CALC-07 | EXT-04 antes de EXT-07 para medir regressão da mudança de prompt |
| 3 — métodos novos e rastreabilidade | CALC-03, CALC-05, EXT-05, EXT-06 | Dependem das auditorias e do dataset-ouro |
| Backlog | INT-01, INT-02, INT-03, EXT-09, EXT-10 | Precisam das camadas acima |

## O que **não** recomendo adicionar agora

- **Estimativa de N pela matéria orgânica**: não há fórmula normativa nos manuais brasileiros; os laboratórios que imprimem "N estimado" usam fator próprio. Entregar isso sem fonte fere a regra "sem manual, não entra".
- **OCR tradicional (Tesseract) como pré-processamento**: o modelo multimodal já lê o PDF; OCR intermediário perde a estrutura de tabela e cria um segundo ponto de erro. Melhor investir em EXT-04/EXT-06.
- **Interface genérica `AgronomicCalculator<Req, Res>` agora**: cada cálculo tem entrada e saída próprias; a interface só ganharia sentido com INT-02 escolhendo cálculos em tempo de execução — decidir lá.

## Fontes consultadas

- Relações entre bases e participação na CTC: [Syngenta — Relação Ca/Mg](https://maisagro.syngenta.com.br/dia-a-dia-do-campo/relacao-ca-mg-solo/) · [Gismonti — Interpretação das relações Ca, Mg, K](https://agronomiacomgismonti.blogspot.com/2012/12/interpretacao-das-relacoes-entre-ca-mg.html) · [Gismonti — Cálculo das saturações de Ca, Mg e K](https://agronomiacomgismonti.blogspot.com/2011/05/calculo-das-saturacoes-de-camg-e-k-do.html) · [Agroadvance — SB, V% e CTC](https://agroadvance.com.br/blog-calculo-soma-de-bases-saturacao-por-bases/)
- Método MG (Al + Ca/Mg): [Agriconline — Cálculo de calagem](https://agriconline.com.br/portal/artigo/calculo-de-calagem/) · [Embrapa — Correção da acidez do solo (2020)](https://www.infoteca.cnptia.embrapa.br/infoteca/bitstream/doc/1127245/1/LV-RecomendacaoSolo-2020-123-133.pdf) · [Gismonti — Calagem pelo método de neutralização do Al e Ca+Mg](https://agronomiacomgismonti.blogspot.com/2011/07/calagem-pelo-metodo-neutralizacao-do-al.html)
- Quantidade de calcário (profundidade, superfície): [Gismonti — Quantidade de calcário em função da área, profundidade e PRNT](https://agronomiacomgismonti.blogspot.com/2012/09/quantidade-de-calcario-em-funcao-da.html) · [Apostila IF Baiano — Calcário](https://www.ifbaiano.edu.br/unidades/valenca/files/2011/05/Apostila-CALCARIO-02.pdf)
- PST e sodicidade: [Embrapa — Guia prático para interpretação de análises de solo (Doc. 206, 2015)](https://www.infoteca.cnptia.embrapa.br/infoteca/bitstream/doc/1042994/1/Doc206.pdf) · [Gismonti — Recuperação de solos salinos e sódicos](https://agronomiacomgismonti.blogspot.com/2012/10/recuperacao-de-solos-salinos-e-sodicos.html)
- Gesso (Raij e alternativas): [Aegro — Cálculo de gessagem](https://aegro.com.br/blog/calculo-de-gessagem/) · [Embrapa — Uso de gesso na agricultura (2020)](https://www.infoteca.cnptia.embrapa.br/infoteca/bitstream/doc/1127247/1/LV-RecomendacaoSolo-2020-135-147.pdf) · [CultiBras — Calculadora Raij et al.](https://www.cultibras.com.br/calculadora-raij-et-al/)
- Edições vigentes: [IAC — Boletim 100 edição 2022](https://www.iac.sp.gov.br/publicacoes/boletim100.php) · [Manual de Calagem e Adubação RS/SC 2016 (AnyFlip)](https://anyflip.com/kdazb/nqeu/basic/51-100) · [Manual RS/SC 2004 (versão internet)](https://www.agrolink.com.br/downloads/manual_de_adubacao_2004_versao_internet.pdf)
- Faixas plausíveis (EXT-02): [NRCS — Soil pH, classes de reação](https://www.nrcs.usda.gov/sites/default/files/2022-10/soil_ph.pdf) · [RBCS — Atributos de solos das Várzeas de Sousa (PB)](http://www.scielo.br/j/rbcs/a/YFN5HnDnp9MMT48XKgPsX6D/?lang=pt) · [RBCS — Organossolos háplicos de várias regiões do Brasil (Ebeling et al., 2011)](https://www.scielo.br/j/rbcs/a/HZCPXJTFVwHs5WwLDtRytCr/?lang=pt) · [Embrapa — Solos com argila de atividade alta do Acre](https://www.embrapa.br/en/busca-de-publicacoes/-/publicacao/402373/caracterizacao-e-formacao-de-solos-com-argila-de-atividade-alta-do-estado-do-acre) · [CBCS 2015 — Chernossolos de rochas calcárias no Oeste potiguar](https://eventossolos.org.br/cbcs2015/arearestrita/arquivos/515.pdf)
- Campos padrão do laudo: [Agriconline — Como interpretar a análise de solo](https://agriconline.com.br/portal/artigo/como-interpretar-a-analise-de-solo/) · [Incaper — Guia de interpretação de análise de solo e foliar](https://biblioteca.incaper.es.gov.br/digital/bitstream/item/40/1/Guia-interpretacao-analise-solo.pdf) · [IAC — Raij et al. 2001, Análise química para avaliação da fertilidade](https://lab.iac.sp.gov.br/Publicacao/Raij_et_al_2001_Metod_Anal_IAC.pdf)
- Extração com LLM (práticas 2026): [Unstract — LLMs for structured data extraction from PDFs](https://unstract.com/blog/comparing-approaches-for-using-llms-for-structured-data-extraction-from-pdfs/) · [arXiv — Real-time trustworthiness scoring for LLM structured outputs](https://arxiv.org/pdf/2603.18014) · [LlamaIndex — Best AI for PDF table extraction](https://www.llamaindex.ai/insights/best-ai-for-pdf-table-extraction)
- Spring AI (Context7, docs oficiais): [Anthropic Chat — PDF e Citations](https://docs.spring.io/spring-ai/reference/api/chat/anthropic-chat.html) · [ChatClient — Schema validation with retry](https://docs.spring.io/spring-ai/reference/api/chatclient.html) · [StructuredOutputValidationAdvisor](https://docs.spring.io/spring-ai/reference/api/advisors-recursive.html)
