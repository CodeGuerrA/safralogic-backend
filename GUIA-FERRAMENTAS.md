# Guia de Ferramentas — GSD + Superpowers

## Regra de ouro
- **GSD** = decide O QUE fazer e EM QUAL ORDEM (planejamento e rastreamento)
- **Superpowers** = decide COMO fazer com qualidade (execução)
- GSD só está ativo quando existe `.planning/STATE.md` no projeto

---

## GSD — Comandos slash (`/gsd:...`)

### Inicialização
| Comando | O que faz |
|---|---|
| `/gsd:new-project` | Inicia um projeto do zero: faz perguntas, gera roadmap e cria `.planning/` |
| `/gsd:map-codebase` | Analisa o código existente com 4 agentes paralelos e gera 7 documentos em `.planning/codebase/` (STACK, ARCHITECTURE, CONVENTIONS, etc.) |
| `/gsd:new-milestone` | Inicia um novo ciclo de desenvolvimento (ex: v1.0 → v2.0). Atualiza o roadmap |

### Planejamento de fase
| Comando | O que faz |
|---|---|
| `/gsd:discuss-phase <n>` | Conversa sobre a visão/abordagem de uma fase ANTES de planejar. Evita planos errados |
| `/gsd:list-phase-assumptions <n>` | Mostra as suposições que o Claude está fazendo sobre a fase antes de começar |
| `/gsd:plan-phase <n>` | Cria o plano detalhado de uma fase (PLAN.md) com tarefas, dependências e critérios de verificação |
| `/gsd:research-phase <n>` | Pesquisa como implementar uma fase antes de planejar (standalone) |

### Execução
| Comando | O que faz |
|---|---|
| `/gsd:execute-phase <n>` | Executa todas as tarefas do plano de uma fase com commits atômicos |
| `/gsd:quick` | Executa uma tarefa rápida com garantias GSD (commit atômico, rastreamento), sem os agentes opcionais |
| `/gsd:progress` | Mostra onde o projeto parou e oferece continuar. **Use sempre ao retomar** |
| `/gsd:resume-work` | Restaura contexto completo de uma sessão anterior |
| `/gsd:pause-work` | Salva contexto ao pausar no meio de uma fase |

### Verificação e qualidade
| Comando | O que faz |
|---|---|
| `/gsd:verify-work` | Valida se o que foi construído realmente funciona (UAT conversacional) |
| `/gsd:validate-phase <n>` | Auditoria retroativa de uma fase concluída: verifica cobertura e preenche lacunas |
| `/gsd:audit-milestone` | Audita um milestone inteiro antes de arquivar: verifica se a intenção original foi cumprida |

### Gestão de fases e tarefas
| Comando | O que faz |
|---|---|
| `/gsd:add-phase` | Adiciona uma nova fase ao final do milestone atual |
| `/gsd:insert-phase` | Insere uma fase urgente como decimal (ex: 2.1) entre fases existentes |
| `/gsd:remove-phase` | Remove uma fase futura do roadmap e renumera as seguintes |
| `/gsd:add-todo` | Captura uma ideia ou tarefa avulsa do contexto atual |
| `/gsd:check-todos` | Lista todos os todos pendentes e seleciona um para trabalhar |

### Finalização e manutenção
| Comando | O que faz |
|---|---|
| `/gsd:complete-milestone X.Y.Z` | Arquiva o milestone concluído e prepara para o próximo ciclo |
| `/gsd:cleanup` | Arquiva diretórios de fases acumulados de milestones concluídos |
| `/gsd:debug "descrição"` | Debug estruturado com estado persistente entre resets de contexto |
| `/gsd:health` | Diagnostica problemas no diretório `.planning/` e oferece reparo |
| `/gsd:update` | Atualiza o GSD para a versão mais recente |
| `/gsd:set-profile` | Troca o perfil de modelo dos agentes: `quality` / `balanced` / `budget` |
| `/gsd:settings` | Configura toggles do workflow GSD |
| `/gsd:help` | Mostra todos os comandos disponíveis com guia de uso |

---

## Superpowers — Skills (`/skill ...`)

### Obrigatórios em qualquer trabalho de código
| Skill | Quando usar | O que faz |
|---|---|---|
| `test-driven-development` | Antes de escrever qualquer código novo | Guia o ciclo RED→GREEN→REFACTOR: escreve teste que falha primeiro, depois implementa |
| `systematic-debugging` | Ao encontrar qualquer bug ou comportamento inesperado | Proíbe fixes sem investigar causa raiz. 4 fases: investigar → padrão → hipótese → implementar |
| `verification-before-completion` | Antes de declarar que algo está pronto ou de fazer commit/PR | Exige rodar comandos de verificação e confirmar output real antes de qualquer afirmação de sucesso |
| `requesting-code-review` | Ao concluir uma feature, antes de considerar a tarefa pronta | Revisa o trabalho contra o plano original e boas práticas |

### Fluxo de desenvolvimento
| Skill | Quando usar | O que faz |
|---|---|---|
| `brainstorming` | Antes de criar features, componentes ou modificar comportamento (só sem GSD ativo) | Explora intenção do usuário, requisitos e design antes de implementar |
| `writing-plans` | Ao ter spec/requisitos para uma tarefa multi-etapas (só sem GSD ativo) | Cria plano de implementação passo a passo antes de tocar no código |
| `executing-plans` | Ao ter um plano escrito para executar numa sessão separada (só sem GSD ativo) | Executa o plano com checkpoints de revisão |
| `using-git-worktrees` | Ao iniciar qualquer feature nova ou antes de executar planos | Cria worktrees git isolados para trabalhar sem afetar a branch principal |
| `finishing-a-development-branch` | Ao terminar a implementação e querer integrar o trabalho | Guia as opções: merge, PR ou limpeza |

### Agentes e paralelismo
| Skill | Quando usar | O que faz |
|---|---|---|
| `subagent-driven-development` | Ao executar planos com tarefas independentes na sessão atual | Coordena subagentes para executar tarefas em paralelo com segurança |
| `dispatching-parallel-agents` | Ao ter 2+ tarefas independentes sem dependências entre si | Lança agentes paralelos sem estado compartilhado para maximizar velocidade |

### Revisão de código
| Skill | Quando usar | O que faz |
|---|---|---|
| `receiving-code-review` | Ao receber feedback de code review | Garante rigor técnico ao avaliar sugestões — não aceita cegamente, verifica antes de implementar |

### Meta / Configuração
| Skill | Quando usar | O que faz |
|---|---|---|
| `writing-skills` | Ao criar ou editar skills | Guia criação de skills novas com estrutura correta |
| `using-superpowers` | No início de qualquer conversa | Estabelece como encontrar e usar skills — invoca antes de qualquer resposta |

---

## Fluxo típico deste projeto (safra-logic-backend)

```
Retomando sessão existente:
  /gsd:progress → mostra estado e continua

Bug encontrado:
  /gsd:debug "descrição" → debug estruturado com estado persistente

Tarefa rápida:
  /gsd:quick → executa com garantias sem agentes pesados

Antes de qualquer commit:
  superpowers:verification-before-completion → confirma que funciona de verdade
```
