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

### CALC-02 · PST — saturação por sódio e alerta de sodicidade
**Por quê:** `SoilSample` já recebe Na, mas nada é feito com ele. Em áreas irrigadas e no semiárido é a variável que decide gesso.
**Critérios de aceite**
- [ ] `PST = 100 × Na / T`, arredondado a 1 casa, devolvido junto dos índices do complexo sortivo quando Na foi informado.
- [ ] Classe: `NORMAL` (< 6 %), `ATTENTION` (6-15 %), `SODIC` (≥ 15 %) — faixas e fonte registradas no `AgronomicMethod`.
- [ ] Sem Na → campo `null`, sem erro.
- [ ] `SoilFertilityIndicesResponse` ganha `sodiumSaturation` e `sodiumSaturationClass` (aditivo, compatível).
**Fonte:** Embrapa — Guia prático para interpretação de resultados de análises de solo (Doc. 206, 2015); Richards (USDA Handbook 60) para o limite de 15 %.
**Âncoras:** `SoilSample.java`, `SoilFertilityIndices.java`, `SoilFertilityIndicesCalculator.java`, `AluminumSaturationClass.java` (copiar o padrão de classe derivada do valor arredondado).
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-03 · Calagem pelo método do alumínio e do Ca+Mg (Minas Gerais, 5ª Aproximação)
**Por quê:** MG hoje cai em `SoilRegion.CERRADO` e recebe só saturação por bases. A CFSEMG indica este método junto do V%, e ele é o usado em café e eucalipto.
**Critérios de aceite**
- [ ] `NC (t/ha) = Y × [Al − (mt × t / 100)] + [X − (Ca + Mg)]`, com `mt` (m% máximo tolerado pela cultura) e `t` (CTC efetiva); quando `mt` não é informado, usar a forma simplificada `Y × Al + [X − (Ca+Mg)]`.
- [ ] `Y` derivado do teor de argila (faixas da 5ª Aproximação) e `X` informado por cultura (enum ou valor livre com limites).
- [ ] Parcela negativa vira zero (Ca+Mg já acima de X não desconta).
- [ ] Correção por PRNT (`100 / PRNT`) igual ao método por V%.
- [ ] `SoilRegion` passa a ter `MINAS_GERAIS` com aviso de método próprio; SP/GO/MT etc. continuam em `CERRADO`.
- [ ] Novo `AgronomicMethod.LIMING_ALUMINUM_CALCIUM_MAGNESIUM` com fonte e premissas.
- [ ] Teste com o exemplo numérico da 5ª Aproximação.
**Fonte:** CFSEMG. Recomendações para o uso de corretivos e fertilizantes em Minas Gerais — 5ª Aproximação. Viçosa, 1999.
**Âncoras:** `LimingRequirementCalculator.java` (padrão a copiar), `SoilRegion.java`, `AgronomicMethod.java`, `LimingRequirementDomainRequest.java`.
**Tamanho:** M · **Depende de:** CALC-06 (auditoria define se SP vira lista própria) · **Etiquetas:** calculadora, fórmula

### CALC-04 · Quantidade de calcário a aplicar: profundidade de incorporação e superfície coberta
**Por quê:** a NC dos manuais é para 0-20 cm em área total. Quem incorpora a 0-10 cm (plantio direto) ou aplica em faixa (perenes) precisa do ajuste, e hoje o sistema só multiplica por área.
**Critérios de aceite**
- [ ] `QC = NC × (SC / 100) × (PF / 20) × (100 / PRNT)`, com `incorporationDepthCm` (padrão 20) e `coveredSurfacePercent` (padrão 100) opcionais nos dois métodos de calagem (V% e SMP) e no de MG.
- [ ] Resposta mostra a NC de referência **e** a quantidade ajustada, com os fatores aplicados, para o agrônomo auditar.
- [ ] Premissas atualizadas no `AgronomicMethod` de cada método.
- [ ] Validação: profundidade entre 5 e 40 cm; superfície entre 1 e 100 %.
**Fonte:** Raij et al., Boletim 100 (IAC) — fórmula geral de quantidade de calcário; Manual RS/SC 2016 para SPD.
**Âncoras:** `LimingRequirementCalculator.java`, `SmpLimingCalculator.java`, DTOs de request em `api/dto/request/`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-05 · Gesso: método de Raij (argila em g/kg, correção até 40 cm) como alternativa à CT 32
**Por quê:** fora do Cerrado o `SoilRegion` já avisa que a dose da CT 32 "pode não valer". Precisa existir a alternativa que o agrônomo de SP usa.
**Critérios de aceite**
- [ ] `NG (kg/ha) = 6 × argila (g/kg)`; aceitar argila em % ou g/kg via `ClayUnit`.
- [ ] Request de gesso ganha `method` (`EMBRAPA_CERRADOS_CT32` padrão | `RAIJ_CLAY_G_KG`); resposta cita o método aplicado.
- [ ] Critério de indicação (m% > 20 % ou Ca < 0,5 cmolc/dm³ na subsuperfície) continua o mesmo nos dois métodos — regra única, sem duplicar.
- [ ] Registrar decisão de design: com 2 métodos de gesso e 3 de calagem, cada calculadora continua uma classe própria (Strategy implícita); só introduzir interface comum se um consumidor precisar escolher em tempo de execução.
**Fonte:** Raij, B. van. Gesso na agricultura (IAC, 2008); Boletim 100 (IAC).
**Âncoras:** `GypsumRequirementCalculator.java`, `GypsumRequirementDomainRequest.java`, `SoilRegion.AVISO_GESSO`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** calculadora, fórmula

### CALC-06 · Auditoria das referências bibliográficas e das tabelas transcritas
**Por quê:** o código cita o Manual RS/SC **2004 (10ª ed.)**, mas a vigente é a **11ª ed. (2016)**; SP está mapeado no Cerrado sem citar o **Boletim 100 ed. 2022** do IAC. Dose com manual desatualizado é dose que o agrônomo não consegue defender.
**Critérios de aceite**
- [ ] Conferir a Tabela SMP transcrita em `SmpLimingCalculator` linha a linha contra a ed. 2016; registrar diferenças (se houver) e atualizar `AgronomicMethod.source`.
- [ ] Decidir se SP vira `SoilRegion.SAO_PAULO` (Boletim 100: V% com V2 por cultura e pH CaCl2) ou continua em `CERRADO` — registrar a decisão no próprio enum.
- [ ] Todas as fontes em `AgronomicMethod` com edição e ano vigentes.
- [ ] Tabela de conferência anexada ao card (foto/print da página do manual ao lado dos valores do código).
**Fonte:** Manual de calagem e adubação RS/SC, 11ª ed., SBCS-NRS, 2016; Boletim 100 — Recomendações de adubação e calagem para o Estado de SP, IAC, ed. 2022.
**Âncoras:** `SmpLimingCalculator.java`, `AgronomicMethod.java`, `SoilRegion.java`.
**Tamanho:** P (pesquisa) · **Depende de:** acesso aos PDFs dos manuais · **Etiquetas:** pesquisa, dívida técnica

### CALC-07 · Identificadores em português na calculadora
**Por quê:** `SmpLimingCalculator` e `SoilRegion` usam `TABELA_6_2`, `criarTabela`, `doseTabelada`, `metodoDeCalagem`, `avisoDeMetodo`, `SUL`, `NAO_DEFINIDA`. Viola o gate de inglês técnico do projeto e destoa do resto do módulo.
**Critérios de aceite**
- [ ] Renomear para inglês (`SMP_TABLE_6_2`, `buildTable`, `tabulatedDose`, `limingMethod`, `methodWarning`, `SOUTH`, `UNDEFINED`), preservando os valores expostos na API (se o enum sair no JSON, manter compatibilidade ou versionar).
- [ ] Nenhum teste muda de resultado; só nomes.
**Âncoras:** `SmpLimingCalculator.java`, `SoilRegion.java`, `TargetPh.coluna`, `SoilRegionTest.java`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** dívida técnica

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

### EXT-02 · Faixas de sanidade por atributo (pega erro de unidade e troca de coluna)
**Por quê:** a reconferência só funciona quando o laudo imprime SB/T/V%. Sem eles, um K lido em mg/dm³ como cmolc (100× maior) entra sem alarme.
**Critérios de aceite**
- [ ] Tabela de faixas plausíveis por atributo na unidade canônica (ex.: pH 3,0-9,0; V% 0-100; argila 0-100 %; Ca 0-30; Mg 0-15; K 0-3; Al 0-10; H+Al 0-30 cmolc/dm³; MO 0-150 g/dm³) — valores como constantes de domínio, com fonte.
- [ ] Valor fora da faixa marca a camada com `ConsistencyStatus.OUT_OF_RANGE` (novo valor no enum) e lista os campos suspeitos.
- [ ] Faixa **não bloqueia** a gravação — só marca; quem decide é o agrônomo (mesma filosofia da reconferência).
- [ ] Heurística de unidade: K > 3 com unidade lida `CMOLC_DM3` sugere `MMOLC_DM3`/`MG_DM3` na mensagem.
**Âncoras:** `ExtractSoilAnalysisService`, `ConsistencyStatus`, `CationConcentrationConverter`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** extração, qualidade

### EXT-03 · Validação de schema com retry na chamada ao modelo
**Por quê:** hoje JSON malformado ou campo fora do contrato cai no `catch` genérico e vira `FAILED`. O Spring AI tem `StructuredOutputValidationAdvisor` (`.entity(X.class, spec -> spec.validateSchema())`): valida contra o schema e reenvia o erro ao modelo até N vezes.
**Critérios de aceite**
- [ ] Confirmar se o advisor existe no 1.1.3 do classpath; se só na 1.1.x posterior/2.0, abrir card de upgrade e registrar.
- [ ] Ativar validação com `maxRepeatAttempts = 2` no adapter (PDF e imagens).
- [ ] Log estruturado com número de tentativas e motivo da falha de schema.
- [ ] Teste do adapter com resposta inválida simulada → segunda tentativa → sucesso.
**Fonte:** docs Spring AI — ChatClient › Schema Validation with Retry; Advisors › StructuredOutputValidationAdvisor.
**Âncoras:** `SpringAiSoilReportExtractionAdapter.java`, `AiConfig.ocrAgent`.
**Tamanho:** P · **Depende de:** — · **Etiquetas:** extração, qualidade, spring-ai

### EXT-04 · Dataset-ouro de laudos e teste de acurácia campo a campo
**Por quê:** sem oráculo, cada mudança de prompt ou de modelo é um chute. A prática de 2026 para extração é comparar contra ground truth curado por humano.
**Critérios de aceite**
- [ ] 8-12 laudos reais anonimizados cobrindo: SP em mmolc/dm³ + P resina + pH CaCl2; Cerrado em cmolc/dm³ + Mehlich-1; RS/SC com índice SMP; laudo por **amostra numerada** (sem profundidade); laudo escaneado (imagem); laudo com 2+ páginas.
- [ ] Para cada laudo, JSON esperado (`ExtractedSoilReport`) revisado por pessoa.
- [ ] Teste de integração **marcado** (`@Tag("llm")`, fora do build padrão — custa API) que roda a extração real e mede: acurácia por campo, exato para unidade/profundidade e tolerância de 1 % para valores.
- [ ] Relatório de acurácia gravado em `target/` e resumido no log; meta inicial ≥ 95 % nos cátions e 100 % nas unidades.
- [ ] Regra registrada: nenhuma mudança de prompt/modelo entra sem rodar este teste.
**Âncoras:** `src/test/.../soilanalysis/infrastructure/extraction/`, `src/test/resources/soil-reports/` (novo).
**Tamanho:** G · **Depende de:** laudos cedidos (Carlos/Yuri/Guilherme) · **Etiquetas:** extração, qualidade, teste

### EXT-05 · Rastreabilidade: de que página e coluna veio cada valor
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

### EXT-06 · Prompt versionado, confirmação de cabeçalho e exemplos por layout de laboratório
**Por quê:** o erro típico do modelo é deslocar coluna (ler Mg na posição do Ca). Pedir que ele **liste os cabeçalhos que enxergou** antes dos valores reduz isso; versionar o prompt permite correlacionar acurácia com mudança.
**Critérios de aceite**
- [ ] `ExtractedSoilReport` ganha `columnHeaders` (lista de cabeçalhos lidos, na ordem) e `promptVersion`.
- [ ] `soil_analyses.prompt_version` gravado junto de `extraction_model`.
- [ ] Prompt sai da constante Java para `src/main/resources/prompts/soil-report-extraction-v2.st` (padrão de `PromptTemplate` do Spring AI), com changelog no topo.
- [ ] 2-3 exemplos few-shot curtos (SP mmolc, Cerrado cmolc, RS/SC SMP) — medir com EXT-04 antes e depois; manter só se melhorar.
**Âncoras:** `SpringAiSoilReportExtractionAdapter.PROMPT`, `SoilAnalysis`, `ExtractSoilAnalysisService`.
**Tamanho:** M · **Depende de:** EXT-04 · **Etiquetas:** extração, qualidade

---

## Lista 3 — Extração: cobertura do laudo e fluxo de revisão

### EXT-07 · Ampliar o contrato do laudo: pH CaCl2, P e K com método, MO com unidade, S, micronutrientes e textura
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

### EXT-08 · Revisão humana das camadas (produzir o estado `REVIEWED`)
**Por quê:** o enum `ExtractionStatus.REVIEWED` existe, a reconferência marca `DIVERGENT`, mas não há como o agrônomo corrigir um valor. A leitura automática sem correção é só um rascunho.
**Critérios de aceite**
- [ ] `PATCH /api/v1/soil-analyses/{id}/layers/{layerId}` aceita os teores editáveis; validação de posse do talhão (multi-tenant) igual aos demais endpoints.
- [ ] Ao salvar, recalcular a reconferência e as faixas de sanidade da camada; `soil_analyses.extraction_status = REVIEWED`, `reviewed_by`, `reviewed_at`.
- [ ] Original preservado: `raw_extraction` não muda; `soil_analysis_layers` ganha `edited_fields` (JSONB com campo → valor original).
- [ ] Reprocessar (`POST /extract`) sobre laudo `REVIEWED` exige confirmação explícita (`?force=true`) para não apagar a revisão.
- [ ] Testes de serviço: edição válida, edição em talhão de outro usuário (403), reprocessamento sem force (409).
**Âncoras:** `SoilAnalysisController`, `ExtractSoilAnalysisService`, `SoilAnalysisLayerPersistenceAdapter`, `ExtractionStatus`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** extração, fluxo, API

### EXT-09 · Laudo com várias amostras → vínculo amostra ↔ talhão
**Por quê:** laboratório entrega um PDF com 10 amostras de 10 talhões. Hoje o upload é por talhão e o laudo inteiro fica preso a um só.
**Critérios de aceite**
- [ ] Upload no nível da fazenda (`POST /farms/{farmId}/soil-analyses`) mantém as camadas com `sampleLabel` e permite mapear cada amostra a um `fieldId` depois.
- [ ] Endpoint de vínculo `PUT /soil-analyses/{id}/layers/{layerId}/field`.
- [ ] Lista por talhão passa a considerar camadas vinculadas, não só o laudo inteiro.
**Âncoras:** `UploadSoilAnalysisService`, `SoilAnalysisLayer.sampleLabel`, `ListSoilAnalysesService`.
**Tamanho:** G · **Depende de:** EXT-08 · **Etiquetas:** extração, fluxo, backlog

### EXT-10 · Métricas de qualidade da extração por laboratório e por modelo
**Por quê:** para saber se um laboratório específico quebra a leitura (layout novo) antes do usuário reclamar.
**Critérios de aceite**
- [ ] Micrometer: contador de extrações por `status` × `labName` × `extractionModel`; histograma de latência; taxa de `DIVERGENT`/`OUT_OF_RANGE`.
- [ ] Tokens de entrada/saída por extração no log (custo).
- [ ] Alerta simples (log WARN) quando a taxa de divergência de um laboratório passa de 20 % em 20 extrações.
**Âncoras:** `ExtractSoilAnalysisService`, `SpringAiSoilReportExtractionAdapter`.
**Tamanho:** P · **Depende de:** EXT-01, EXT-02 · **Etiquetas:** extração, observabilidade

---

## Lista 4 — Integração calculadora ↔ laudo (depois das listas 1-3)

### INT-01 · Classes de interpretação (baixo / médio / alto) por manual regional
**Por quê:** número sem classe não orienta. "P = 8 mg/dm³" é baixo em resina (SP) e médio em Mehlich-1 no Cerrado argiloso — a classe depende do método e da textura.
**Critérios de aceite**
- [ ] Tabelas de classes para P (por método e argila), K, Ca, Mg, MO, V%, m%, S, B, Cu, Fe, Mn, Zn — uma por `SoilRegion`, transcritas na íntegra com fonte (Cerrado: Sousa & Lobato 2004; SP: Boletim 100 ed. 2022; RS/SC: Manual 2016; MG: 5ª Aproximação).
- [ ] Domínio: `SoilInterpretation` recebe camada + região e devolve classe por atributo; sem tabela para a região → `NOT_AVAILABLE`, nunca chute.
- [ ] Endpoint `GET /soil-analyses/{id}/layers/{layerId}/interpretation`.
- [ ] Testes com os exemplos das tabelas.
**Âncoras:** `SoilRegion`, `SoilAnalysisLayer`, novo `agrocalculator/domain/service/SoilInterpretationService`.
**Tamanho:** G · **Depende de:** EXT-07, CALC-06 · **Etiquetas:** calculadora, interpretação

### INT-02 · Diagnóstico automático do talhão após a extração
**Por quê:** hoje o usuário precisa abrir a calculadora e escolher cada cálculo. Se a camada 0-20 está lida e consistente, os índices, o balanço de cátions e a calagem sugerida podem nascer prontos.
**Critérios de aceite**
- [ ] Listener pós-extração (`SoilAnalysisExtractedEvent`, novo) gera `SoilCalculation` de índices e balanço para cada camada `OK`; calagem só para 0-20 cm com V2 padrão da região; gesso só se houver camada 20-40.
- [ ] Camada `DIVERGENT`/`OUT_OF_RANGE` **não** gera cálculo — gera pendência de revisão.
- [ ] `SoilCalculation` ganha `soilAnalysisLayerId` (origem) e `generatedAutomatically = true`.
- [ ] Idempotente: reprocessar a extração substitui os cálculos automáticos daquele laudo, sem tocar nos manuais.
**Âncoras:** `SoilAnalysisUploadedListener` (padrão de evento a copiar), `SaveSoilCalculationService`, `SoilCalculation`.
**Tamanho:** M · **Depende de:** CALC-01, EXT-01, EXT-02 · **Etiquetas:** integração, evento

### INT-03 · Recomendação de adubação NPK por cultura (soja e milho primeiro)
**Por quê:** é o que o produtor quer no fim; mas depende de classe de P/K por método (INT-01) e de tabela por cultura e expectativa de produtividade.
**Critérios de aceite**
- [ ] Só soja e milho, só Cerrado (Sousa & Lobato 2004) na primeira versão; demais culturas/regiões → `NOT_AVAILABLE`.
- [ ] Entrada: classe de P e K (INT-01), produtividade esperada, sistema (plantio direto/convencional).
- [ ] Saída: kg/ha de P₂O₅ e K₂O com fonte e premissas; conversão para produto comercial fica para o frontend.
- [ ] N para soja = 0 (FBN) com premissa explícita; N para milho pela tabela do manual, sem estimar N pela MO.
**Tamanho:** G · **Depende de:** INT-01 · **Etiquetas:** calculadora, fórmula, backlog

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
- Campos padrão do laudo: [Agriconline — Como interpretar a análise de solo](https://agriconline.com.br/portal/artigo/como-interpretar-a-analise-de-solo/) · [Incaper — Guia de interpretação de análise de solo e foliar](https://biblioteca.incaper.es.gov.br/digital/bitstream/item/40/1/Guia-interpretacao-analise-solo.pdf) · [IAC — Raij et al. 2001, Análise química para avaliação da fertilidade](https://lab.iac.sp.gov.br/Publicacao/Raij_et_al_2001_Metod_Anal_IAC.pdf)
- Extração com LLM (práticas 2026): [Unstract — LLMs for structured data extraction from PDFs](https://unstract.com/blog/comparing-approaches-for-using-llms-for-structured-data-extraction-from-pdfs/) · [arXiv — Real-time trustworthiness scoring for LLM structured outputs](https://arxiv.org/pdf/2603.18014) · [LlamaIndex — Best AI for PDF table extraction](https://www.llamaindex.ai/insights/best-ai-for-pdf-table-extraction)
- Spring AI (Context7, docs oficiais): [Anthropic Chat — PDF e Citations](https://docs.spring.io/spring-ai/reference/api/chat/anthropic-chat.html) · [ChatClient — Schema validation with retry](https://docs.spring.io/spring-ai/reference/api/chatclient.html) · [StructuredOutputValidationAdvisor](https://docs.spring.io/spring-ai/reference/api/advisors-recursive.html)
