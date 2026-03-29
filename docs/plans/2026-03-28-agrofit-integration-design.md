# Design: Integração AGROFIT ao Agente de IA

**Data:** 2026-03-28
**Contexto:** SafraLogic Backend — AI Module (Spring AI 1.1.3)

## Problema

O agente já responde questões agronômicas via RespondeAgro (Q&A técnico Embrapa).
Falta a capacidade de consultar **quais defensivos agrícolas estão legalmente registrados**
no MAPA para uma dada cultura/praga — informação que o LLM não pode responder
de seu próprio conhecimento.

## Solução

Adicionar `AgrofitTools` como segundo `@Tool` no `chatAgent` e `toolsAgent`,
seguindo exatamente o mesmo padrão do `RespondeAgroApiTools`.

## Separação de Responsabilidades

| Ferramenta | Responde | Exemplo de trigger |
|---|---|---|
| `RespondeAgroApiTools` | Como/Por quê (conhecimento técnico) | "Como controlar ferrugem na soja?" |
| `AgrofitTools` | Qual produto (registro MAPA) | "Quais fungicidas são registrados para ferrugem na soja?" |

O LLM decide qual tool chamar via `@Tool description`. Em perguntas compostas,
chama ambas sequencialmente e unifica a resposta.

## Arquivos Novos (4)

```
infrastructure/external/embrapa/agrofit/
  ├── AgrofitClient.java           — HTTP GET /search/produtos-formulados
  ├── AgrofitProdutoResult.java    — record limpo (marca, praga, toxicologia)
  └── AgrofitSearchResponse.java   — JSON mapping com @JsonIgnoreProperties
infrastructure/tools/
  └── AgrofitTools.java            — @Tool searchProdutosFormulados(...)
```

## Arquivos Modificados (2)

- `AgroApiProperties.java` — adicionar campo `agrofitBaseUrl`
- `AiConfig.java` — registrar `AgrofitTools` em `chatAgent` e `toolsAgent`

## Decisões Técnicas

- **Auth:** reusar `AgroApiClient.getValidToken()` — mesmo OAuth2 da AgroAPI Embrapa
- **Endpoint principal:** `GET /search/produtos-formulados` (parâmetros: `cultura`, `praga_nome_comum`, `ingrediente_ativo`)
- **Limite:** 5 produtos por busca (evitar overflow do context window)
- **Sem endpoints de listagem:** `/culturas`, `/pragas`, etc. não são expostos ao LLM (YAGNI)
- **Config:** 1 campo novo em `AgroApiProperties` — sem nova classe de properties

## Estratégia de Testes (TDD)

1. `AgrofitClientTest` — mock RestClient, valida mapeamento de resposta da API
2. `AgrofitToolsTest` — mock AgrofitClient, valida formatação do texto entregue ao LLM
