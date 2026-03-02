---
name: implementar
description: Implementa uma funcionalidade no SafraLogic seguindo SOLID, arquitetura hexagonal e padrões do projeto. Use quando o usuário pedir para implementar, criar, adicionar ou desenvolver qualquer feature, classe, endpoint ou módulo.
argument-hint: [descrição da funcionalidade a implementar]
---

Você deve implementar: **$ARGUMENTS**

## Processo obrigatório — siga SEMPRE nesta ordem

### FASE 1 — Planejamento com sequential-thinking

Antes de escrever qualquer linha de código, use o `mcp__sequential-thinking__sequentialthinking` para planejar.

O raciocínio deve cobrir obrigatoriamente:
1. O que precisa ser criado (camadas, classes, interfaces)
2. Onde cada artefato vai viver na arquitetura hexagonal do projeto
3. Quais arquivos existentes serão modificados
4. Dependências e injeções necessárias
5. Possíveis problemas e como evitá-los

Só avance para o código após o sequential-thinking concluir com `nextThoughtNeeded: false`.

---

### FASE 2 — Implementação seguindo SOLID + Hexagonal

#### S — Single Responsibility
- Cada classe tem **uma única razão para mudar**
- Controller não tem lógica de negócio
- Service não conhece HTTP nem JPA diretamente
- Adapter não tem regras de domínio

#### O — Open/Closed
- Estenda comportamento via **interfaces e ports**, não modificando classes existentes
- Novas funcionalidades entram por novos adapters/implementações

#### L — Liskov Substitution
- Implementações de ports devem ser intercambiáveis
- Nenhuma implementação deve quebrar o contrato da interface

#### I — Interface Segregation
- Ports pequenos e focados — uma port por responsabilidade
- Não force classes a implementar métodos que não usam

#### D — Dependency Inversion
- **Domínio nunca importa infraestrutura**
- Controller → Service → Port (interface) ← Adapter (implementação)
- Injeção sempre por construtor com `@RequiredArgsConstructor`

---

### FASE 3 — Estrutura de pacotes obrigatória

Respeite a estrutura do projeto:

```
modules/<modulo>/
  api/
    controller/     → @RestController, sem lógica
    dto/
      request/      → record com @Schema e validações
      response/     → record com @Schema
  application/
    service/        → @Service, orquestra, converte DTOs
  domain/
    dto/            → records puros, sem Swagger
    port/           → interfaces (contratos)
  infrastructure/
    adapter/        → @Component, implementa ports
    exception/      → exceções específicas do módulo
```

---

### FASE 4 — Checklist antes de finalizar

Antes de declarar a implementação concluída, verifique:

- [ ] Nenhuma classe de domínio importa Spring, JPA ou framework externo
- [ ] Toda injeção de dependência é por construtor (`@RequiredArgsConstructor` ou construtor explícito)
- [ ] Nenhum import não utilizado
- [ ] Controller só chama service, service só chama port
- [ ] DTOs de API (`api/dto`) são separados dos DTOs de domínio (`domain/dto`)
- [ ] Logs com `@Slf4j` nos pontos de entrada e saída de cada camada
- [ ] Exceções específicas (`AiIntegrationException` ou equivalente do módulo) — nunca `RuntimeException` genérico

---

### Referências do projeto

- Modelo de Controller: `AgentController.java`
- Modelo de Service: `AgentService.java`
- Modelo de Port: `AgentChatPort.java`
- Modelo de Adapter: `SpringAiAgentAdapter.java`
- Modelo de Request DTO: `AgentChatRequest.java`
