# Design: AgroTermos como Camada Semântica — Integração Harmônica das 3 APIs Embrapa

**Data:** 2026-04-02  
**Status:** ~~Aprovado~~ → **REVERTIDO em 19/08/2026. Não descreve o sistema atual.**

> O AgroTermos foi removido do módulo de IA: a API passou a responder HTTP 500
> em todas as chamadas (fault WSO2 101500 "Error in Sender", falha do gateway
> da Embrapa em alcançar o serviço por trás dele), sem previsão de volta e sem
> ação possível do nosso lado. Com o mesmo token e no mesmo gateway, Agrofit e
> RespondeAgro seguem respondendo normalmente — e são as duas fontes que o
> sistema usa hoje.
>
> Com isso caiu junto a premissa central deste documento: não existe mais etapa
> de normalização semântica antes das outras APIs. O `consultarEspecialistaManejo`
> (RespondeAgro) virou a porta de entrada e recebe os sintomas junto da cultura;
> o Agrofit recebe o alvo que ele identificou.
>
> O texto abaixo fica como registro da decisão de abril, não como referência do
> que existe. Ver o commit da remoção para o estado atual.

---

## Problema

As 3 APIs (AgroTermos, RespondeAgro, Agrofit) operam em silos:
- `AGROTERMOS_QUERY` → só terminologia
- `AGROFIT_QUERY` → só produtos registrados
- `RESPONDE_AGRO_QUERY` → só manejo

Apenas `ORCHESTRATOR_QUERY` coordenava as 3, mas sem normalização semântica prévia — cada sub-agente recebia o termo "cru" do usuário, sujeito a ambiguidade ("lagarta" pode ser qualquer espécie).

---

## Solução

AgroTermos assume o papel de **camada semântica obrigatória** que roda ANTES de qualquer chamada às outras APIs. Seu output (termos canônicos, tipos de entidade, relações) alimenta as chamadas subsequentes.

### Pipeline

```
User query
    ↓
Router → SIMPLE_AGRO_QUERY ou ORCHESTRATOR_QUERY
    ↓
OrchestratorWorker (único ponto de entrada agronômico)
    │
    ├─ STEP 1 (SEMPRE): consultarDicionarioAgrotermos
    │     → Normaliza termos (lagarta → praga, soja → cultura)
    │     → Resolve ambiguidade (lagarta → Spodoptera spp.)
    │     → Extrai relações semânticas (praga↔cultura, doença↔hospedeiro)
    │     → Produz termos canônicos para steps seguintes
    │
    ├─ STEP 2 (SEMPRE): consultarEspecialistaManejo
    │     → Usa termos canônicos do Step 1
    │     → Manejo integrado, MIP, monitoramento, diagnóstico, NDE
    │
    └─ STEP 3 (CONDITIONAL): consultarLegislacaoAgrofit
          → Ativado quando: usuário menciona defensivos/fungicidas/inseticidas/
            herbicidas/produtos OU "o que usar" / "qual produto" / "tratamento químico"
          → Usa termos canônicos do Step 1
          → Produtos registrados, bulas PDF, grupos FRAC/IRAC
```

### Exemplos

| Query | Route | Steps |
|---|---|---|
| "o que é ferrugem asiática?" | SIMPLE_AGRO | AgroTermos → RespondeAgro |
| "como manejar lagarta na soja?" | SIMPLE_AGRO | AgroTermos → RespondeAgro |
| "lagarta na soja quais defensivos?" | ORCHESTRATOR | AgroTermos → RespondeAgro → Agrofit |
| "ferrugem na soja, o que é, como tratar e qual produto?" | ORCHESTRATOR | AgroTermos → RespondeAgro → Agrofit |

---

## Arquivos Alterados

### 1. `RouteDecision.java`
- Remover: `AGROTERMOS_QUERY`, `AGROFIT_QUERY`, `RESPONDE_AGRO_QUERY`
- Adicionar: `SIMPLE_AGRO_QUERY`

### 2. `AiConfig.java` (Router prompt)
- Remover as 3 categorias individuais
- `SIMPLE_AGRO_QUERY`: manejo, diagnóstico, "o que é", sem intenção de produto
- `ORCHESTRATOR_QUERY`: produtos + manejo, ou query multi-domínio

### 3. `AiService.java`
- `SIMPLE_AGRO_QUERY` → `orchestratorWorker.query()`
- `ORCHESTRATOR_QUERY` → `orchestratorWorker.query()`

### 4. `OrchestratorWorker.java`
- Substituir os 7 TYPEs por pipeline em 3 steps com Step 3 condicional
- Orchestrator passa termos canônicos do AgroTermos para as chamadas seguintes

### 5. `AgrofitTools.java`
- Remover a tool `searchCultura` — era usada para validar/normalizar nomes de cultura
- Essa responsabilidade passa para o AgroTermos (Step 1 do pipeline)
- `AgrofitTools` fica com apenas `searchProdutosFormulados`

### 6. `AgrofitWorker.java` (SYSTEM_PROMPT)
- Remover a seção "TOOL CALLING STRATEGY" que menciona `searchCultura`
- Remover instrução de chamar `searchCultura` para nomes científicos/abreviados
- Simplificar: o worker agora só recebe termos já normalizados pelo AgroTermos

---

## Restrições

- Workers individuais (`AgrofitWorker`, `AgroTermosWorker`, `RespondeAgroWorker`) continuam existindo como sub-agentes chamados por `OrchestratorTools`
- `AiConfig.java`: beans `agroTermosAgent`, `agrofitAgent`, `respondeAgroAgent` continuam sem mudança
- Sem novos arquivos Java — apenas modificações nos existentes
