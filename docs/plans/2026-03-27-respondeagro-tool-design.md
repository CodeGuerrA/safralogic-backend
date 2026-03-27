# Design: Integração RespondeAgro como @Tool no chatAgent

**Data:** 2026-03-27
**Status:** Aprovado

## Contexto

A API RespondeAgro da Embrapa oferece busca na coleção "500 Perguntas 500 Respostas" — base de conhecimento técnico-agrícola com Q&A sobre culturas, manejo, pragas, solo, etc.

O `chatAgent` é o agente principal do SafraLogic para conversas agrícolas gerais. Integrar a RespondeAgro como `@Tool` permite que o LLM busque respostas baseadas em conhecimento oficial da Embrapa sob demanda.

## Decisão de Design

**Abordagem escolhida:** `@Tool` no chatAgent (Spring AI tool calling nativo).

O LLM decide autonomamente quando chamar a tool com base na pergunta do usuário. Zero overhead para perguntas fora do escopo agrícola. Padrão idêntico ao `ProducerTools` já existente no projeto.

## Credenciais

- **Token URL:** `https://api.cnptia.embrapa.br/token`
- **Base URL:** `https://api.cnptia.embrapa.br/respondeagro/v1`
- **Grant type:** client_credentials (OAuth2)
- **Aplicação WSO2:** safralogic (100K req/mês)

## Arquitetura

```
Usuário → AiController → AiService → chatAgent (ChatClient)
                                          ↓ (LLM decide chamar)
                                    AgroApiTools.searchAgroKnowledge()
                                          ↓
                                    AgroApiClient (HTTP + token cache)
                                          ↓
                                    api.cnptia.embrapa.br/respondeagro/v1
```

## Componentes

### Novos

| Componente | Pacote | Responsabilidade |
|---|---|---|
| `AgroApiProperties` | `infrastructure/config` | `@ConfigurationProperties("agroapi")` com tokenUrl, baseUrl, clientId, clientSecret |
| `AgroApiTokenResponse` | `infrastructure/adapter/agro` | Record de deserialização do token OAuth2 |
| `AgroApiSearchResponse` | `infrastructure/adapter/agro` | Record de deserialização da resposta de busca |
| `AgroApiResult` | `domain/dto` | Record puro: question, answer, book, chapter |
| `AgroApiClient` | `infrastructure/adapter/agro` | HTTP client: obtém token, cacheia, faz busca |
| `AgroApiTools` | `infrastructure/tools` | `@Tool searchAgroKnowledge(query)` — formata resultado para o LLM |

### Modificados

| Arquivo | Mudança |
|---|---|
| `AiConfig.chatAgent` | Adicionar `.defaultTools(agroApiTools)` |
| `application.properties` | Adicionar 4 propriedades `agroapi.*` |

## Contrato da Tool

```java
@Tool(description = "Search Embrapa's RespondeAgro knowledge base for technical agricultural Q&A. "
    + "Use for questions about crops, soil management, pests, diseases, fertilization, and farming practices.")
public String searchAgroKnowledge(String query)
```

**Retorno para o LLM:**
```
Found N results from Embrapa's RespondeAgro knowledge base:

[1] Book: Soja | Chapter: Doenças
Q: Como controlar a ferrugem asiática da soja?
A: O controle deve ser feito com fungicidas registrados...

Source: 500 Perguntas 500 Respostas - Soja (2019)
```

## Token Cache

O token OAuth2 tem validade de 3600s. O `AgroApiClient` armazena o token e o timestamp de expiração em campos de instância. Antes de cada chamada, verifica se o token ainda é válido (com margem de 60s). Se expirado, renova automaticamente.

## Tratamento de Erros

- Token inválido/expirado → renovação automática
- API indisponível → lança `AiIntegrationException` com mensagem clara
- Nenhum resultado encontrado → retorna mensagem informando que não há dados na base

## Configuração application.properties

```properties
agroapi.token-url=https://api.cnptia.embrapa.br/token
agroapi.base-url=https://api.cnptia.embrapa.br/respondeagro/v1
agroapi.client-id=vCceCi_Ggyyo4LSO5YfaicqFsJQa
agroapi.client-secret=Y3mJvfv4aK99Rwfu9_NQ6a7fJRUa
```
