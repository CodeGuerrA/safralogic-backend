# MCP Servers — Referência de Ferramentas

> MCPs configurados no Claude Code (`~/.claude.json`).
> Excluído: **n8n-mcp** (automação de workflows).
> Atualizado em: 2026-02-27

---

## Índice

1. [context7](#1-context7)
2. [github](#2-github)
3. [playwright](#3-playwright)
4. [postgresql](#4-postgresql)
5. [sequential-thinking](#5-sequential-thinking)
6. [notebooklm](#6-notebooklm)

---

## 1. context7

**Pacote:** `@upstash/context7-mcp@latest`
**Propósito:** Busca documentação e exemplos de código atualizados de qualquer biblioteca diretamente no contexto do Claude, sem depender do knowledge cutoff.

| Ferramenta | O que faz |
|---|---|
| `resolve-library-id` | Recebe o nome de uma lib (ex: `"spring boot"`, `"react"`) e retorna o ID interno do Context7 para essa biblioteca. Deve ser chamado **antes** de `query-docs`. |
| `query-docs` | Dado um `library-id` (obtido acima) e um tópico/query, retorna trechos de documentação oficial e exemplos de código relevantes. |

**Fluxo típico:**
```
resolve-library-id("spring ai") → /spring-projects/spring-ai
query-docs(libraryId="/spring-projects/spring-ai", query="ChatClient streaming")
```

---

## 2. github

**Pacote:** `@modelcontextprotocol/server-github`
**Propósito:** Acesso completo à API do GitHub — repositórios, issues, PRs, commits, busca de código.

### Repositórios

| Ferramenta | O que faz |
|---|---|
| `search_repositories` | Busca repositórios por query (ex: `"spring-ai language:java"`). |
| `create_repository` | Cria um novo repositório no GitHub. |
| `fork_repository` | Faz fork de um repositório existente. |
| `get_file_contents` | Lê o conteúdo de um arquivo dentro de um repositório (raw). |
| `create_or_update_file` | Cria ou atualiza um arquivo em um repositório (commit direto). |
| `push_files` | Envia múltiplos arquivos de uma vez para um repositório (batch commit). |
| `create_branch` | Cria uma nova branch em um repositório. |
| `list_commits` | Lista os commits de uma branch/repositório. |

### Issues

| Ferramenta | O que faz |
|---|---|
| `create_issue` | Cria uma nova issue com título, corpo, labels e assignees. |
| `get_issue` | Retorna os detalhes de uma issue específica (por número). |
| `list_issues` | Lista as issues de um repositório com filtros (state, labels, assignee). |
| `update_issue` | Atualiza título, corpo, estado (open/closed) ou labels de uma issue. |
| `add_issue_comment` | Adiciona um comentário a uma issue existente. |
| `search_issues` | Busca issues e PRs por query em todo o GitHub. |

### Pull Requests

| Ferramenta | O que faz |
|---|---|
| `create_pull_request` | Cria um PR com título, descrição, branch base e head. |
| `get_pull_request` | Retorna detalhes de um PR específico. |
| `list_pull_requests` | Lista os PRs de um repositório com filtros. |
| `get_pull_request_files` | Lista os arquivos alterados em um PR. |
| `get_pull_request_status` | Retorna o status de CI/checks de um PR. |
| `get_pull_request_comments` | Lista os comentários inline de um PR. |
| `get_pull_request_reviews` | Lista as reviews de um PR com status (approved, changes_requested). |
| `create_pull_request_review` | Cria uma review em um PR (approve, request changes, comment). |
| `update_pull_request_branch` | Atualiza a branch de um PR com a base mais recente (rebase/merge). |
| `merge_pull_request` | Faz o merge de um PR (merge, squash ou rebase). |

### Busca

| Ferramenta | O que faz |
|---|---|
| `search_code` | Busca por trechos de código em repositórios do GitHub. |
| `search_users` | Busca usuários e organizações no GitHub. |

---

## 3. playwright

**Pacote:** `@playwright/mcp@latest`
**Propósito:** Automação completa de browser — navegar, interagir, capturar telas, testar UIs, preencher formulários e coletar dados de páginas web.

### Navegação

| Ferramenta | O que faz |
|---|---|
| `browser_navigate` | Abre uma URL no browser. |
| `browser_navigate_back` | Volta para a página anterior (equivalente ao botão Voltar). |
| `browser_wait_for` | Aguarda um seletor CSS/XPath aparecer na página antes de continuar. |

### Interação com Página

| Ferramenta | O que faz |
|---|---|
| `browser_click` | Clica em um elemento identificado por seletor. |
| `browser_type` | Digita texto em um campo de input/textarea. |
| `browser_fill_form` | Preenche múltiplos campos de um formulário de uma vez. |
| `browser_press_key` | Pressiona uma tecla (ex: `Enter`, `Escape`, `Tab`). |
| `browser_hover` | Move o mouse sobre um elemento (útil para tooltips/dropdowns). |
| `browser_drag` | Arrastar e soltar de um elemento para outro. |
| `browser_select_option` | Seleciona uma opção em um `<select>`. |
| `browser_file_upload` | Faz upload de arquivo em um input do tipo `file`. |
| `browser_handle_dialog` | Aceita ou cancela dialogs do browser (alert, confirm, prompt). |

### Captura e Inspeção

| Ferramenta | O que faz |
|---|---|
| `browser_take_screenshot` | Tira um screenshot da página atual (retorna imagem). |
| `browser_snapshot` | Retorna um snapshot acessível da página (árvore de elementos). |
| `browser_console_messages` | Retorna as mensagens do console do browser (logs, erros, warnings). |
| `browser_network_requests` | Lista as requisições de rede feitas pela página (URL, status, tipo). |
| `browser_evaluate` | Executa JavaScript arbitrário na página e retorna o resultado. |
| `browser_run_code` | Executa um script Playwright completo no contexto do browser. |

### Gerenciamento

| Ferramenta | O que faz |
|---|---|
| `browser_tabs` | Lista as abas abertas no browser. |
| `browser_resize` | Redimensiona a janela do browser (largura × altura). |
| `browser_install` | Instala os browsers necessários para o Playwright. |
| `browser_close` | Fecha o browser e encerra a sessão. |

---

## 4. postgresql

**Pacote:** `@modelcontextprotocol/server-postgres`
**Conexão:** `postgresql://postgres:****@localhost:5433/safralogic`
**Propósito:** Executa queries SQL diretamente no banco de dados PostgreSQL do SafraLogic.

| Ferramenta | O que faz |
|---|---|
| `query` | Executa qualquer query SQL (SELECT, INSERT, UPDATE, DELETE, DDL) e retorna os resultados. Permite inspecionar schema, dados e realizar operações diretamente no banco `safralogic`. |

**Exemplos de uso:**
```sql
-- Listar tabelas
SELECT table_name FROM information_schema.tables WHERE table_schema = 'public';

-- Consultar dados
SELECT * FROM usuarios LIMIT 10;
```

---

## 5. sequential-thinking

**Pacote:** `@modelcontextprotocol/server-sequential-thinking`
**Propósito:** Força o Claude a raciocinar passo a passo de forma estruturada antes de responder, especialmente útil para problemas complexos que exigem múltiplos passos lógicos.

| Ferramenta | O que faz |
|---|---|
| `sequentialthinking` | Recebe um problema e uma sequência de pensamentos estruturados. Cada pensamento pode revisar ou ramificar pensamentos anteriores. Retorna uma resposta final consolidada após completar o raciocínio. Ideal para debugging, arquitetura de sistemas e resolução de problemas multi-etapas. |

---

## 6. notebooklm

**Pacote:** `notebooklm-mcp@latest`
**Propósito:** Integra com o Google NotebookLM — criar, gerenciar e consultar notebooks de IA com fontes de conhecimento próprias.

### Autenticação

| Ferramenta | O que faz |
|---|---|
| `setup_auth` | Configura a autenticação com o Google NotebookLM (OAuth). |
| `re_auth` | Re-autentica quando a sessão expira. |

### Gestão de Notebooks

| Ferramenta | O que faz |
|---|---|
| `add_notebook` | Cria um novo notebook com título e fontes (URLs, textos, arquivos). |
| `list_notebooks` | Lista todos os notebooks disponíveis na conta. |
| `get_notebook` | Retorna os detalhes de um notebook específico (fontes, metadados). |
| `select_notebook` | Seleciona um notebook como contexto ativo para perguntas. |
| `update_notebook` | Atualiza título ou adiciona/remove fontes de um notebook. |
| `remove_notebook` | Remove um notebook permanentemente. |
| `search_notebooks` | Busca notebooks por nome ou conteúdo. |
| `get_library_stats` | Retorna estatísticas gerais da biblioteca (total de notebooks, fontes). |

### Interação com Conteúdo

| Ferramenta | O que faz |
|---|---|
| `ask_question` | Faz uma pergunta ao notebook selecionado e recebe resposta baseada nas fontes adicionadas. |

### Sessões

| Ferramenta | O que faz |
|---|---|
| `list_sessions` | Lista as sessões ativas do NotebookLM. |
| `close_session` | Fecha uma sessão específica. |
| `reset_session` | Reinicia a sessão atual. |
| `get_health` | Verifica o status da conexão com o NotebookLM. |
| `cleanup_data` | Limpa dados temporários e cache da sessão. |

---

## Resumo Rápido

| MCP | # Tools | Uso Principal |
|---|---|---|
| **github** | 26 | Gerenciar repositórios, issues, PRs e busca de código |
| **playwright** | 22 | Automação de browser e testes de UI |
| **notebooklm** | 16 | Criar e consultar bases de conhecimento no Google NotebookLM |
| **context7** | 2 | Buscar documentação atualizada de bibliotecas |
| **postgresql** | 1 | Executar queries no banco safralogic |
| **sequential-thinking** | 1 | Raciocínio estruturado passo a passo |
