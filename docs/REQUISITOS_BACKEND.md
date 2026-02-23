# Documento de Requisitos de Software - Best Whip Connect Backend

**Projeto:** Best Whip Connect
**Versao:** 1.0
**Data:** 01/02/2026
**Metodologia:** Baseado no SWEBOK v4 (Software Engineering Body of Knowledge)
**Stack Backend:** Java 21 + Spring Boot 4.0.1 + PostgreSQL + Keycloak

---

## Sumario

1. [Introducao](#1-introducao)
2. [Escopo do Sistema](#2-escopo-do-sistema)
3. [Requisitos Funcionais](#3-requisitos-funcionais)
4. [Entidades de Dominio](#4-entidades-de-dominio)
5. [Endpoints da API REST](#5-endpoints-da-api-rest)
6. [Requisitos Nao-Funcionais](#6-requisitos-nao-funcionais)
7. [Requisitos de Seguranca](#7-requisitos-de-seguranca)
8. [Integracoes Externas](#8-integracoes-externas)
9. [Estado Atual vs Necessario](#9-estado-atual-vs-necessario)
10. [Plano de Modulos](#10-plano-de-modulos)
11. [Glossario](#11-glossario)

---

## 1. Introducao

### 1.1 Proposito

Este documento especifica os requisitos de software para o backend do sistema **Best Whip Connect**, uma plataforma de comunicacao via WhatsApp para empresas que permite envio de campanhas em massa, gestao de contatos, engajamento em tempo real (chat), e gerenciamento de instancias WhatsApp via Evolution API.

### 1.2 Escopo

O backend deve fornecer uma API REST completa para suportar todas as telas e funcionalidades ja implementadas no frontend. O sistema opera com arquitetura modular (DDD - Domain-Driven Design) e utiliza Keycloak como Identity Provider (IdP).

### 1.3 Definicoes e Acronimos

| Sigla | Significado |
|-------|-------------|
| RBAC | Role-Based Access Control |
| IdP | Identity Provider |
| JWT | JSON Web Token |
| SLA | Service Level Agreement |
| CRM | Customer Relationship Management |
| CSV | Comma-Separated Values |
| DDD | Domain-Driven Design |
| DTO | Data Transfer Object |

### 1.4 Referencias

- SWEBOK v4 - IEEE Computer Society
- OWASP Top 10 (2021)
- Evolution API Documentation
- Keycloak Admin REST API
- Spring Security OAuth2 Resource Server

---

## 2. Escopo do Sistema

### 2.1 Visao Geral

```
+------------------+       +------------------+       +------------------+
|                  |       |                  |       |                  |
|    Frontend      | <---> |    Backend       | <---> |   Keycloak       |
|   (Vite + JS)   |  REST |  (Spring Boot)   | Admin |   (IdP/OAuth2)   |
|                  |       |                  |  API  |                  |
+------------------+       +--------+---------+       +------------------+
                                    |
                           +--------+---------+
                           |                  |
                           |   PostgreSQL     |
                           |   (best_whip)    |
                           |                  |
                           +--------+---------+
                                    |
                           +--------+---------+
                           |                  |
                           |  Evolution API   |
                           |  (WhatsApp)      |
                           |                  |
                           +------------------+
                                    |
                           +--------+---------+
                           |                  |
                           |  Agendor CRM     |
                           |  (Integracao)    |
                           |                  |
                           +------------------+
```

### 2.2 Usuarios/Atores do Sistema

| Ator | Descricao | Role Keycloak |
|------|-----------|---------------|
| **Admin** | Acesso total: gerencia usuarios, instancias, campanhas, integracao | `admin` |
| **Supervisor** | Gerencia campanhas, visualiza todas conversas, gerencia contatos | `manager` |
| **Usuario** | Opera campanhas proprias, responde conversas atribuidas | `user` |

### 2.3 Permissoes (RBAC)

O frontend implementa um sistema granular de permissoes no formato `recurso:acao`. O backend deve validar estas permissoes:

```
users:create, users:read, users:update, users:delete
campaigns:create, campaigns:read, campaigns:update, campaigns:delete, campaigns:send
contacts:create, contacts:read, contacts:update, contacts:delete, contacts:import
instances:create, instances:read, instances:update, instances:delete
integrations:read, integrations:configure
engagement:read, engagement:reply, engagement:assign
profile:read, profile:update
security:change-password
```

**Regras de heranca:**
- `admin` → `all` (todas as permissoes)
- `manager` → `campaigns:*`, `contacts:*`, `engagement:*`, `profile:*`
- `user` → `campaigns:read`, `contacts:read`, `engagement:read`, `engagement:reply`, `profile:*`

---

## 3. Requisitos Funcionais

### 3.1 Modulo de Autenticacao e Autorizacao (AUTH)

> **Status:** Parcialmente implementado (Keycloak configurado)

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-AUTH-01 | O sistema deve autenticar usuarios via Keycloak OAuth2/OIDC | CRITICA |
| RF-AUTH-02 | O sistema deve validar JWT tokens em todas requisicoes protegidas | CRITICA |
| RF-AUTH-03 | O sistema deve suportar refresh de tokens JWT | ALTA |
| RF-AUTH-04 | O sistema deve implementar logout (revogacao de token no Keycloak) | ALTA |
| RF-AUTH-05 | O sistema deve suportar recuperacao de senha via email com codigo temporario | ALTA |
| RF-AUTH-06 | O sistema deve implementar rate limiting no login (max 5 tentativas, bloqueio 15min) | ALTA |
| RF-AUTH-07 | O sistema deve retornar dados do usuario autenticado (role, permissions) no login | ALTA |
| RF-AUTH-08 | O sistema deve validar permissoes RBAC em cada endpoint protegido | CRITICA |

**Fluxo de Login esperado pelo frontend:**
```
POST /api/v1/auth/login
Request: { "username": "string", "password": "string" }
Response: {
  "accessToken": "jwt-string",
  "refreshToken": "jwt-string",
  "expiresIn": 3600,
  "user": {
    "id": 1,
    "username": "carlos.garcia",
    "name": "Carlos Garcia",
    "email": "carlos@email.com",
    "role": "admin",
    "permissions": ["all"],
    "avatar": null,
    "isActive": true
  }
}
```

### 3.2 Modulo de Usuarios (USER)

> **Status:** Parcialmente implementado (CRUD basico + Keycloak sync)

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-USER-01 | O sistema deve criar usuarios sincronizando com Keycloak | CRITICA |
| RF-USER-02 | O sistema deve gerar username unico automaticamente (baseado no nome) | CRITICA |
| RF-USER-03 | O sistema deve gerar senha temporaria e enviar email de boas-vindas | CRITICA |
| RF-USER-04 | O sistema deve listar usuarios com paginacao | ALTA |
| RF-USER-05 | O sistema deve permitir atualizar dados do usuario (nome, email) | ALTA |
| RF-USER-06 | O sistema deve permitir excluir usuario (soft-delete ou cascade Keycloak) | ALTA |
| RF-USER-07 | O sistema deve permitir atribuir roles (admin, manager, user) | ALTA |
| RF-USER-08 | O sistema deve permitir alteracao de senha (requer senha atual) | ALTA |
| RF-USER-09 | O sistema deve permitir reset de senha por admin (sem senha atual) | MEDIA |
| RF-USER-10 | O sistema deve retornar contagem de usuarios por role (dashboard Admin) | MEDIA |
| RF-USER-11 | O sistema deve normalizar emails (lowercase, trim) | ALTA |
| RF-USER-12 | O sistema deve impedir emails duplicados | CRITICA |

**Entidade esperada pelo frontend (UserResponse):**
```json
{
  "id": 1,
  "username": "carlos.garcia",
  "firstName": "Carlos",
  "lastName": "Garcia",
  "email": "carlos@email.com",
  "role": "admin",
  "permissions": ["all"],
  "avatar": null,
  "isActive": true,
  "createdAt": "2026-01-15T10:30:00Z",
  "updatedAt": "2026-01-20T14:00:00Z"
}
```

### 3.3 Modulo de Perfil (PROFILE)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-PROF-01 | O sistema deve retornar dados completos do usuario autenticado | ALTA |
| RF-PROF-02 | O sistema deve permitir edicao do perfil (nome, email) | ALTA |
| RF-PROF-03 | O sistema deve permitir upload de avatar (imagem) | MEDIA |
| RF-PROF-04 | O sistema deve permitir alteracao de senha com validacao da senha atual | ALTA |
| RF-PROF-05 | O sistema deve listar sessoes ativas do usuario (via Keycloak) | BAIXA |
| RF-PROF-06 | O sistema deve permitir encerrar outras sessoes (via Keycloak) | BAIXA |

### 3.4 Modulo de Campanhas (CAMPAIGN)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-CAMP-01 | O sistema deve permitir criar campanhas com nome, descricao e mensagem | CRITICA |
| RF-CAMP-02 | O sistema deve suportar variaveis na mensagem: `{nome}`, `{primeiro_nome}`, `{empresa}`, `{produto}` | CRITICA |
| RF-CAMP-03 | O sistema deve suportar anexo de imagem (media) na campanha | ALTA |
| RF-CAMP-04 | O sistema deve permitir agendar campanha para data/hora futura | ALTA |
| RF-CAMP-05 | O sistema deve suportar recorrencia (diaria, semanal, mensal) | MEDIA |
| RF-CAMP-06 | O sistema deve selecionar instancia(s) WhatsApp para envio | CRITICA |
| RF-CAMP-07 | O sistema deve suportar rotacao de instancias no envio | MEDIA |
| RF-CAMP-08 | O sistema deve permitir envio imediato ("Enviar Agora") | CRITICA |
| RF-CAMP-09 | O sistema deve gerenciar ciclo de vida: `draft -> scheduled -> sending -> completed/failed` | CRITICA |
| RF-CAMP-10 | O sistema deve permitir pausar campanha em andamento | ALTA |
| RF-CAMP-11 | O sistema deve permitir retomar campanha pausada | ALTA |
| RF-CAMP-12 | O sistema deve permitir cancelar campanha | ALTA |
| RF-CAMP-13 | O sistema deve duplicar campanha existente | MEDIA |
| RF-CAMP-14 | O sistema deve rastrear estatisticas: total, enviados, entregues, falhas | CRITICA |
| RF-CAMP-15 | O sistema deve calcular taxas: delivery rate, failure rate, progresso | ALTA |
| RF-CAMP-16 | O sistema deve listar campanhas com paginacao e filtros por status | ALTA |
| RF-CAMP-17 | O sistema deve gerar relatorio da campanha | MEDIA |
| RF-CAMP-18 | O sistema deve substituir variaveis da mensagem por dados do contato no envio | CRITICA |
| RF-CAMP-19 | O sistema deve listar historico de campanhas | ALTA |

**Status da Campanha (Maquina de Estados):**
```
          +-------+
          | DRAFT |
          +---+---+
              |
     +--------+--------+
     |                  |
+----v----+      +------v------+
| SENDING |      | SCHEDULED   |
+----+----+      +------+------+
     |                  |
     +--------+---------+
              |
     +--------+--------+
     |        |        |
+----v-+ +---v---+ +--v-------+
|PAUSED| |FAILED | |COMPLETED |
+----+-+ +-------+ +----------+
     |
+----v-----+
| CANCELLED|
+----------+
```

**Entidade Campaign:**
```json
{
  "id": "UUID",
  "name": "string (obrigatorio)",
  "description": "string (opcional)",
  "status": "enum(draft, scheduled, sending, paused, completed, failed, cancelled)",
  "messageTemplate": "string (obrigatorio, max 1000 chars)",
  "totalContacts": "integer",
  "sentCount": "integer",
  "deliveredCount": "integer",
  "failedCount": "integer",
  "scheduledAt": "datetime (nullable)",
  "startedAt": "datetime (nullable)",
  "completedAt": "datetime (nullable)",
  "instanceId": "UUID (FK -> Instance)",
  "mediaAttachments": "jsonb (array de objetos {url, type, size})",
  "createdBy": "Long (FK -> User)",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}
```

### 3.5 Modulo de Templates de Mensagem (TEMPLATE)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-TMPL-01 | O sistema deve permitir criar templates de mensagem com nome, conteudo e categoria | ALTA |
| RF-TMPL-02 | O sistema deve suportar categorias: `default`, `custom`, `system` | ALTA |
| RF-TMPL-03 | O sistema deve extrair variaveis automaticamente do conteudo (`{variavel}`) | MEDIA |
| RF-TMPL-04 | O sistema deve validar conteudo (max 1000 caracteres) | ALTA |
| RF-TMPL-05 | O sistema deve listar templates disponiveis | ALTA |
| RF-TMPL-06 | O sistema deve permitir criar campanha a partir de template | ALTA |
| RF-TMPL-07 | O sistema deve permitir editar e excluir templates | ALTA |

**Entidade Template:**
```json
{
  "id": "UUID",
  "name": "string (obrigatorio)",
  "content": "string (obrigatorio, max 1000 chars)",
  "category": "enum(default, custom, system)",
  "variables": "jsonb (array de strings extraidas)",
  "createdBy": "Long (FK -> User)",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}
```

### 3.6 Modulo de Contatos (CONTACT)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-CONT-01 | O sistema deve permitir criar contatos com nome, telefone, email, empresa | CRITICA |
| RF-CONT-02 | O sistema deve validar formato de telefone brasileiro (10-13 digitos) | CRITICA |
| RF-CONT-03 | O sistema deve formatar telefone para formato WhatsApp (com codigo 55) | ALTA |
| RF-CONT-04 | O sistema deve suportar tags em contatos (VIP, Lead, Cliente, etc.) | ALTA |
| RF-CONT-05 | O sistema deve suportar metadata customizada (chave-valor) | MEDIA |
| RF-CONT-06 | O sistema deve suportar grupos de contatos | MEDIA |
| RF-CONT-07 | O sistema deve permitir importacao em massa via CSV | CRITICA |
| RF-CONT-08 | O sistema deve validar CSV antes da importacao (formato, campos obrigatorios) | ALTA |
| RF-CONT-09 | O sistema deve listar contatos com paginacao, busca e filtros | ALTA |
| RF-CONT-10 | O sistema deve permitir filtrar por status (Ativo, Novo, Inativo) | ALTA |
| RF-CONT-11 | O sistema deve permitir filtrar por tags | ALTA |
| RF-CONT-12 | O sistema deve permitir busca por nome, empresa ou telefone | ALTA |
| RF-CONT-13 | O sistema deve permitir bloquear/desbloquear contato | MEDIA |
| RF-CONT-14 | O sistema deve registrar data da ultima interacao | ALTA |
| RF-CONT-15 | O sistema deve impedir telefones duplicados | CRITICA |
| RF-CONT-16 | O sistema deve sincronizar contatos com Agendor CRM | MEDIA |

**Entidade Contact:**
```json
{
  "id": "UUID",
  "name": "string (obrigatorio)",
  "phone": "string (obrigatorio, unico)",
  "email": "string (nullable)",
  "company": "string (nullable)",
  "status": "enum(active, new, inactive)",
  "tags": "jsonb (array de strings)",
  "groupIds": "jsonb (array de UUIDs)",
  "metadata": "jsonb (objeto chave-valor)",
  "isValid": "boolean (default true)",
  "isBlocked": "boolean (default false)",
  "lastInteractionAt": "datetime (nullable)",
  "createdBy": "Long (FK -> User)",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}
```

### 3.7 Modulo de Instancias WhatsApp (INSTANCE)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-INST-01 | O sistema deve criar instancias WhatsApp via Evolution API | CRITICA |
| RF-INST-02 | O sistema deve armazenar dados da instancia localmente (cache/DB) | ALTA |
| RF-INST-03 | O sistema deve obter QR Code para conexao de instancia | CRITICA |
| RF-INST-04 | O sistema deve verificar status de conexao de instancias | CRITICA |
| RF-INST-05 | O sistema deve listar todas instancias com status atual | ALTA |
| RF-INST-06 | O sistema deve exibir estatisticas (mensagens enviadas/recebidas) | MEDIA |
| RF-INST-07 | O sistema deve permitir desconectar instancia | ALTA |
| RF-INST-08 | O sistema deve permitir excluir instancia | ALTA |
| RF-INST-09 | O sistema deve armazenar dados do perfil WhatsApp (nome, foto) | MEDIA |
| RF-INST-10 | O sistema deve registrar data da ultima conexao | ALTA |

**Status da Instancia:**
```
connected | disconnected | connecting | qr_code | error
```

**Entidade Instance:**
```json
{
  "id": "UUID",
  "name": "string (obrigatorio)",
  "instanceKey": "string (unico, gerado pela Evolution API)",
  "status": "enum(connected, disconnected, connecting, qr_code, error)",
  "phoneNumber": "string (nullable)",
  "qrCode": "text (nullable, base64)",
  "profileName": "string (nullable)",
  "profilePicture": "string (nullable, URL)",
  "messagesSent": "integer (default 0)",
  "messagesReceived": "integer (default 0)",
  "lastConnectedAt": "datetime (nullable)",
  "createdBy": "Long (FK -> User)",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}
```

### 3.8 Modulo de Engajamento / Chat (ENGAGEMENT)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-ENG-01 | O sistema deve receber mensagens de entrada via webhook da Evolution API | CRITICA |
| RF-ENG-02 | O sistema deve armazenar historico de conversas (mensagens in/out) | CRITICA |
| RF-ENG-03 | O sistema deve listar conversas com filtros: waiting, replied, all | ALTA |
| RF-ENG-04 | O sistema deve suportar filtro de atribuicao: mine, unassigned, all | ALTA |
| RF-ENG-05 | O sistema deve permitir busca por nome em conversas | ALTA |
| RF-ENG-06 | O sistema deve retornar overview: enviados, entregues, respondidos, aguardando | ALTA |
| RF-ENG-07 | O sistema deve suportar atribuicao de conversa a um agente (multi-agent) | CRITICA |
| RF-ENG-08 | O sistema deve enviar mensagem automatica ao assumir conversa | ALTA |
| RF-ENG-09 | O sistema deve permitir envio de respostas texto pelo chat | CRITICA |
| RF-ENG-10 | O sistema deve rastrear status: sent, delivered, read, waiting, replied | ALTA |
| RF-ENG-11 | O sistema deve calcular tempo de espera (SLA) por conversa | ALTA |
| RF-ENG-12 | O sistema deve permitir marcar conversa como lida/resolvida | ALTA |
| RF-ENG-13 | O sistema deve suportar peek logic (visualizar sem marcar como respondido) | MEDIA |
| RF-ENG-14 | O sistema deve retornar detalhes do cliente (nome, telefone) | ALTA |
| RF-ENG-15 | O sistema deve suportar polling ou WebSocket para atualizacoes em tempo real | ALTA |

**Entidades de Engajamento:**

**Conversation:**
```json
{
  "id": "UUID",
  "contactId": "UUID (FK -> Contact)",
  "instanceId": "UUID (FK -> Instance)",
  "status": "enum(waiting, replied, read, resolved)",
  "assignedTo": "Long (FK -> User, nullable)",
  "lastMessageAt": "datetime",
  "waitingSince": "datetime (nullable)",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}
```

**Message:**
```json
{
  "id": "UUID",
  "conversationId": "UUID (FK -> Conversation)",
  "direction": "enum(inbound, outbound)",
  "type": "enum(text, image, button, list, poll)",
  "content": "text",
  "mediaUrl": "string (nullable)",
  "status": "enum(sent, delivered, read, failed)",
  "externalId": "string (nullable, ID da Evolution API)",
  "sentBy": "Long (FK -> User, nullable, apenas outbound)",
  "createdAt": "datetime"
}
```

### 3.9 Modulo de Integracoes (INTEGRATION)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-INT-01 | O sistema deve suportar integracao com Agendor CRM | MEDIA |
| RF-INT-02 | O sistema deve sincronizar contatos do CRM (importar para contatos locais) | MEDIA |
| RF-INT-03 | O sistema deve registrar logs de sincronizacao (terminal-style) | BAIXA |
| RF-INT-04 | O sistema deve exibir status da integracao (conectado, ultimo sync, contatos ativos) | MEDIA |
| RF-INT-05 | O sistema deve permitir configurar credenciais da integracao | MEDIA |
| RF-INT-06 | O sistema deve rastrear "jobs criados hoje" | BAIXA |
| RF-INT-07 | O sistema deve ser extensivel para novas integracoes no futuro | BAIXA |

**Entidade Integration:**
```json
{
  "id": "UUID",
  "type": "enum(agendor, hubspot, pipedrive, ...)",
  "name": "string",
  "status": "enum(active, inactive, error)",
  "config": "jsonb (credenciais encriptadas, URLs, etc.)",
  "lastSyncAt": "datetime (nullable)",
  "activeContacts": "integer (default 0)",
  "jobsCreatedToday": "integer (default 0)",
  "createdBy": "Long (FK -> User)",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}

**SyncLog:**
{
  "id": "UUID",
  "integrationId": "UUID (FK -> Integration)",
  "action": "string",
  "status": "enum(success, error, warning)",
  "message": "text",
  "details": "jsonb",
  "createdAt": "datetime"
}
```

### 3.10 Modulo de Envio de Mensagens (MESSAGING)

> **Status:** Nao implementado

| ID | Requisito | Prioridade |
|----|-----------|------------|
| RF-MSG-01 | O sistema deve enviar mensagens de texto via Evolution API | CRITICA |
| RF-MSG-02 | O sistema deve enviar mensagens com imagem (media) | ALTA |
| RF-MSG-03 | O sistema deve enviar mensagens com botoes (max 3) | MEDIA |
| RF-MSG-04 | O sistema deve enviar mensagens com lista | MEDIA |
| RF-MSG-05 | O sistema deve enviar enquetes/polls (2-12 opcoes) | BAIXA |
| RF-MSG-06 | O sistema deve implementar fila de envio para campanhas (evitar bloqueio) | CRITICA |
| RF-MSG-07 | O sistema deve implementar delay entre mensagens (anti-ban, default 1200ms) | CRITICA |
| RF-MSG-08 | O sistema deve simular "digitando" (presence: composing) | ALTA |
| RF-MSG-09 | O sistema deve tratar erros de envio e registrar falhas individuais | ALTA |
| RF-MSG-10 | O sistema deve receber callbacks de status (sent, delivered, read) via webhook | ALTA |

---

## 4. Entidades de Dominio (Diagrama ER)

### 4.1 Mapa de Entidades

```
+------------------+       +-------------------+       +------------------+
|      User        |       |    Campaign        |       |   Template       |
+------------------+       +-------------------+       +------------------+
| id (PK)          |       | id (PK, UUID)     |       | id (PK, UUID)    |
| username         |  1:N  | name              |       | name             |
| email (unique)   |<------| description       |       | content          |
| keycloakId (unq) |       | status            |       | category         |
| firstName        |       | messageTemplate   |       | variables (jsonb)|
| lastName         |       | totalContacts     |       | createdBy (FK)   |
| role             |       | sentCount         |       | createdAt        |
| permissions(json)|       | deliveredCount    |       | updatedAt        |
| avatar           |       | failedCount       |       +------------------+
| isActive         |       | scheduledAt       |
| createdAt        |       | startedAt         |
| updatedAt        |       | completedAt       |
+--------+---------+       | instanceId (FK)   |
         |                 | mediaAttach (jsonb)|
         | 1:N             | createdBy (FK)    |
         |                 | createdAt         |
+--------v---------+       | updatedAt         |
|  Conversation    |       +-------------------+
+------------------+              |
| id (PK, UUID)    |              | N:M
| contactId (FK)   |       +------v------------+
| instanceId (FK)  |       | CampaignContact   |
| status           |       +-------------------+
| assignedTo (FK)  |       | campaignId (FK)   |
| lastMessageAt    |       | contactId (FK)    |
| waitingSince     |       | status            |
| createdAt        |       | sentAt            |
| updatedAt        |       | deliveredAt       |
+--------+---------+       | errorMessage      |
         |                 +-------------------+
         | 1:N
+--------v---------+       +-------------------+
|    Message       |       |    Contact        |
+------------------+       +-------------------+
| id (PK, UUID)    |       | id (PK, UUID)     |
| conversationId   |       | name              |
| direction        |       | phone (unique)    |
| type             |       | email             |
| content          |       | company           |
| mediaUrl         |       | status            |
| status           |       | tags (jsonb)      |
| externalId       |       | groupIds (jsonb)  |
| sentBy (FK)      |       | metadata (jsonb)  |
| createdAt        |       | isValid           |
+------------------+       | isBlocked         |
                           | lastInteractionAt |
+------------------+       | createdBy (FK)    |
|   Instance       |       | createdAt         |
+------------------+       | updatedAt         |
| id (PK, UUID)    |       +-------------------+
| name             |
| instanceKey(unq) |       +-------------------+
| status           |       |  Integration      |
| phoneNumber      |       +-------------------+
| qrCode           |       | id (PK, UUID)     |
| profileName      |       | type              |
| profilePicture   |       | name              |
| messagesSent     |       | status            |
| messagesReceived |       | config (jsonb)    |
| lastConnectedAt  |       | lastSyncAt        |
| createdBy (FK)   |       | activeContacts    |
| createdAt        |       | createdBy (FK)    |
| updatedAt        |       | createdAt         |
+------------------+       | updatedAt         |
                           +-------------------+
```

### 4.2 Tabela Associativa CampaignContact

Esta tabela e essencial para rastrear o status de envio de cada contato em cada campanha:

```json
{
  "id": "UUID (PK)",
  "campaignId": "UUID (FK -> Campaign)",
  "contactId": "UUID (FK -> Contact)",
  "status": "enum(pending, sent, delivered, read, failed)",
  "sentAt": "datetime (nullable)",
  "deliveredAt": "datetime (nullable)",
  "readAt": "datetime (nullable)",
  "errorMessage": "string (nullable)",
  "variableValues": "jsonb (valores substituidos para este contato)"
}
```

### 4.3 Entidade ContactGroup (Opcional - Futuro)

```json
{
  "id": "UUID",
  "name": "string",
  "description": "string",
  "createdBy": "Long (FK -> User)",
  "createdAt": "datetime"
}
```

---

## 5. Endpoints da API REST

### 5.1 Autenticacao (`/api/v1/auth`)

| Metodo | Endpoint | Descricao | Auth |
|--------|----------|-----------|------|
| POST | `/api/v1/auth/login` | Login via Keycloak (retorna JWT + dados user) | Publico |
| POST | `/api/v1/auth/logout` | Revoga token no Keycloak | JWT |
| POST | `/api/v1/auth/refresh` | Renova token JWT | RefreshToken |
| POST | `/api/v1/auth/forgot-password` | Envia email de recuperacao | Publico |
| POST | `/api/v1/auth/reset-password` | Reseta senha com codigo | Publico |

### 5.2 Usuarios (`/api/v1/users`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/users` | Listar usuarios (paginado) | `users:read` |
| POST | `/api/v1/users` | Criar usuario | `users:create` |
| GET | `/api/v1/users/{id}` | Buscar usuario por ID | `users:read` |
| PUT | `/api/v1/users/{id}` | Atualizar usuario | `users:update` |
| DELETE | `/api/v1/users/{id}` | Excluir usuario | `users:delete` |
| POST | `/api/v1/users/{id}/change-password` | Admin alterar senha | `users:update` |
| GET | `/api/v1/users/stats` | Contagem por role | `users:read` |

### 5.3 Perfil (`/api/v1/profile`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/profile` | Dados do usuario logado | Autenticado |
| PUT | `/api/v1/profile` | Atualizar perfil | Autenticado |
| POST | `/api/v1/profile/avatar` | Upload de avatar | Autenticado |
| POST | `/api/v1/profile/change-password` | Alterar senha propria | Autenticado |
| GET | `/api/v1/profile/sessions` | Listar sessoes ativas | Autenticado |
| DELETE | `/api/v1/profile/sessions` | Encerrar outras sessoes | Autenticado |

### 5.4 Campanhas (`/api/v1/campaigns`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/campaigns` | Listar campanhas (paginado, filtro status) | `campaigns:read` |
| POST | `/api/v1/campaigns` | Criar campanha | `campaigns:create` |
| GET | `/api/v1/campaigns/{id}` | Buscar campanha por ID | `campaigns:read` |
| PUT | `/api/v1/campaigns/{id}` | Atualizar campanha (apenas draft) | `campaigns:update` |
| DELETE | `/api/v1/campaigns/{id}` | Excluir campanha (apenas draft) | `campaigns:delete` |
| POST | `/api/v1/campaigns/{id}/send` | Iniciar envio | `campaigns:send` |
| POST | `/api/v1/campaigns/{id}/pause` | Pausar envio | `campaigns:send` |
| POST | `/api/v1/campaigns/{id}/resume` | Retomar envio | `campaigns:send` |
| POST | `/api/v1/campaigns/{id}/cancel` | Cancelar campanha | `campaigns:send` |
| POST | `/api/v1/campaigns/{id}/duplicate` | Duplicar campanha | `campaigns:create` |
| GET | `/api/v1/campaigns/{id}/stats` | Estatisticas da campanha | `campaigns:read` |
| GET | `/api/v1/campaigns/{id}/report` | Relatorio detalhado | `campaigns:read` |
| GET | `/api/v1/campaigns/history` | Historico de campanhas | `campaigns:read` |

### 5.5 Templates (`/api/v1/templates`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/templates` | Listar templates | `campaigns:read` |
| POST | `/api/v1/templates` | Criar template | `campaigns:create` |
| GET | `/api/v1/templates/{id}` | Buscar template | `campaigns:read` |
| PUT | `/api/v1/templates/{id}` | Atualizar template | `campaigns:update` |
| DELETE | `/api/v1/templates/{id}` | Excluir template | `campaigns:delete` |
| POST | `/api/v1/templates/{id}/create-campaign` | Criar campanha de template | `campaigns:create` |

### 5.6 Contatos (`/api/v1/contacts`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/contacts` | Listar contatos (paginado, busca, filtros) | `contacts:read` |
| POST | `/api/v1/contacts` | Criar contato | `contacts:create` |
| GET | `/api/v1/contacts/{id}` | Buscar contato por ID | `contacts:read` |
| PUT | `/api/v1/contacts/{id}` | Atualizar contato | `contacts:update` |
| DELETE | `/api/v1/contacts/{id}` | Excluir contato | `contacts:delete` |
| POST | `/api/v1/contacts/import` | Importar CSV (multipart) | `contacts:import` |
| POST | `/api/v1/contacts/sync-crm` | Sincronizar com CRM | `contacts:import` |
| PATCH | `/api/v1/contacts/{id}/block` | Bloquear contato | `contacts:update` |
| PATCH | `/api/v1/contacts/{id}/unblock` | Desbloquear contato | `contacts:update` |

**Query params para listagem:**
- `page` (int, default 0)
- `size` (int, default 20)
- `search` (string, busca em nome/empresa/telefone)
- `status` (enum: active, new, inactive)
- `tags` (string, comma-separated)
- `sort` (string, ex: "name,asc")

### 5.7 Instancias (`/api/v1/instances`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/instances` | Listar instancias | `instances:read` |
| POST | `/api/v1/instances` | Criar instancia (via Evolution API) | `instances:create` |
| GET | `/api/v1/instances/{id}` | Buscar instancia | `instances:read` |
| PUT | `/api/v1/instances/{id}` | Atualizar dados locais | `instances:update` |
| DELETE | `/api/v1/instances/{id}` | Excluir instancia | `instances:delete` |
| GET | `/api/v1/instances/{id}/qr-code` | Obter QR Code | `instances:read` |
| GET | `/api/v1/instances/{id}/status` | Verificar status conexao | `instances:read` |
| POST | `/api/v1/instances/{id}/disconnect` | Desconectar instancia | `instances:update` |

### 5.8 Engajamento (`/api/v1/engagement`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/engagement/overview` | Metricas resumidas (funnel) | `engagement:read` |
| GET | `/api/v1/engagement/conversations` | Feed de conversas (filtros) | `engagement:read` |
| GET | `/api/v1/engagement/conversations/{id}` | Detalhes de conversa | `engagement:read` |
| GET | `/api/v1/engagement/conversations/{id}/messages` | Historico de mensagens | `engagement:read` |
| POST | `/api/v1/engagement/conversations/{id}/messages` | Enviar resposta | `engagement:reply` |
| POST | `/api/v1/engagement/conversations/{id}/assign` | Atribuir a agente | `engagement:assign` |
| PATCH | `/api/v1/engagement/conversations/{id}/read` | Marcar como lida | `engagement:reply` |
| PATCH | `/api/v1/engagement/conversations/{id}/resolve` | Marcar como resolvida | `engagement:reply` |

**Query params para feed:**
- `filter` (enum: waiting, replied, all)
- `assignment` (enum: mine, unassigned, all)
- `search` (string, busca por nome)
- `userId` (Long, ID do agente logado)

### 5.9 Integracoes (`/api/v1/integrations`)

| Metodo | Endpoint | Descricao | Permissao |
|--------|----------|-----------|-----------|
| GET | `/api/v1/integrations` | Listar integracoes | `integrations:read` |
| GET | `/api/v1/integrations/{id}` | Detalhes integracao | `integrations:read` |
| PUT | `/api/v1/integrations/{id}/config` | Configurar integracao | `integrations:configure` |
| POST | `/api/v1/integrations/{id}/sync` | Disparar sync manual | `integrations:configure` |
| GET | `/api/v1/integrations/{id}/logs` | Logs de sincronizacao | `integrations:read` |

### 5.10 Webhooks (`/api/v1/webhooks`)

| Metodo | Endpoint | Descricao | Auth |
|--------|----------|-----------|------|
| POST | `/api/v1/webhooks/evolution/messages` | Receber mensagens da Evolution API | API Key |
| POST | `/api/v1/webhooks/evolution/status` | Receber updates de status | API Key |
| POST | `/api/v1/webhooks/evolution/connection` | Receber updates de conexao | API Key |

---

## 6. Requisitos Nao-Funcionais

### 6.1 Performance (SWEBOK - Qualidade de Software)

| ID | Requisito |
|----|-----------|
| RNF-PERF-01 | Endpoints de listagem devem responder em < 500ms para ate 1000 registros |
| RNF-PERF-02 | Importacao CSV deve processar ate 10.000 contatos de forma assincrona |
| RNF-PERF-03 | Envio de campanha deve processar em background (async) sem bloquear a API |
| RNF-PERF-04 | Polling do engagement deve suportar 50 requisicoes simultaneas por instancia |
| RNF-PERF-05 | Fila de envio deve processar com delay configuravel entre mensagens (default 1.2s) |

### 6.2 Confiabilidade

| ID | Requisito |
|----|-----------|
| RNF-REL-01 | Falha no envio de uma mensagem nao deve interromper o envio das demais |
| RNF-REL-02 | Queda de conexao com Evolution API deve pausar campanha automaticamente |
| RNF-REL-03 | Criacao de usuario deve implementar rollback Keycloak ↔ DB em caso de falha |
| RNF-REL-04 | Emails devem implementar retry com backoff exponencial |
| RNF-REL-05 | Sistema deve retomar campanhas pausadas por falha apos reconexao |

### 6.3 Escalabilidade

| ID | Requisito |
|----|-----------|
| RNF-ESC-01 | O sistema deve suportar multiplas instancias WhatsApp simultaneas |
| RNF-ESC-02 | O sistema deve suportar rotacao de instancias para distribuicao de carga |
| RNF-ESC-03 | O banco de dados deve suportar indices otimizados para buscas frequentes |

### 6.4 Manutenibilidade

| ID | Requisito |
|----|-----------|
| RNF-MAN-01 | Codigo deve seguir DDD com separacao clara: api, application, domain, infrastructure |
| RNF-MAN-02 | Todos DTOs devem usar MapStruct para conversao |
| RNF-MAN-03 | Exceptions devem usar exception handler global centralizado |
| RNF-MAN-04 | Logs devem ser estruturados (SLF4J + Logback) |
| RNF-MAN-05 | API deve ser documentada via OpenAPI/Swagger |

### 6.5 Usabilidade da API

| ID | Requisito |
|----|-----------|
| RNF-API-01 | Respostas de erro devem seguir formato padronizado (AdvancedErrorResponseDTO) |
| RNF-API-02 | Paginacao deve seguir padrao Spring Page (page, size, totalElements, totalPages) |
| RNF-API-03 | Datas devem ser retornadas em formato ISO 8601 (UTC) |
| RNF-API-04 | IDs de entidades de negocio devem ser UUID, exceto User (Long auto-increment) |

---

## 7. Requisitos de Seguranca

### 7.1 Autenticacao e Autorizacao

| ID | Requisito | Referencia OWASP |
|----|-----------|------------------|
| RS-01 | JWT deve ser validado em cada requisicao (assinatura, expiracao, issuer) | A07:2021 |
| RS-02 | Implementar rate limiting no login (5 tentativas / 15min lockout) | A07:2021 |
| RS-03 | Passwords devem seguir politica: min 8 chars, upper, lower, number, special | A07:2021 |
| RS-04 | Tokens devem ter expiracao curta (1h access, 24h refresh) | A07:2021 |
| RS-05 | RBAC deve ser enforced no backend (nao confiar no frontend) | A01:2021 |
| RS-06 | Implementar @PreAuthorize ou filtros de permissao em cada endpoint | A01:2021 |

### 7.2 Protecao de Dados

| ID | Requisito | Referencia OWASP |
|----|-----------|------------------|
| RS-07 | Sanitizar todas entradas do usuario (XSS, SQL Injection) | A03:2021 |
| RS-08 | Usar prepared statements/JPA (nunca concatenar SQL) | A03:2021 |
| RS-09 | Credenciais de integracao devem ser encriptadas no banco (AES-256) | A02:2021 |
| RS-10 | Senhas nunca devem ser retornadas em responses | A04:2021 |
| RS-11 | Logs nao devem conter dados sensiveis (senhas, tokens, dados pessoais) | A09:2021 |
| RS-12 | CORS deve ser restrito ao dominio do frontend | A05:2021 |

### 7.3 Validacao de Entrada

| ID | Requisito |
|----|-----------|
| RS-13 | Validar tamanho maximo de todos os campos de texto |
| RS-14 | Validar formato de email (RFC 5322) |
| RS-15 | Validar formato de telefone brasileiro |
| RS-16 | Validar tipos MIME em uploads de imagem (apenas image/jpeg, image/png, image/webp) |
| RS-17 | Limitar tamanho de upload (max 5MB por imagem) |
| RS-18 | Validar CSV antes de processamento (headers, encoding, tamanho) |

### 7.4 Seguranca de Webhook

| ID | Requisito |
|----|-----------|
| RS-19 | Webhooks da Evolution API devem ser autenticados via API Key no header |
| RS-20 | Validar IP de origem dos webhooks (whitelist) |
| RS-21 | Implementar idempotencia em webhooks (evitar processamento duplicado) |

### 7.5 Seguranca de Infraestrutura

| ID | Requisito |
|----|-----------|
| RS-22 | Comunicacao com Keycloak deve ser via HTTPS em producao |
| RS-23 | Comunicacao com Evolution API deve ser via HTTPS |
| RS-24 | Database credentials devem usar environment variables (nao hardcoded) |
| RS-25 | Implementar health checks sem expor dados sensiveis |
| RS-26 | Desabilitar endpoints de debug (actuator) em producao |

---

## 8. Integracoes Externas

### 8.1 Keycloak (Identity Provider)

**Proposito:** Autenticacao, gerenciamento de usuarios, OAuth2/OIDC

| Operacao | Endpoint Keycloak |
|----------|-------------------|
| Criar usuario | `POST /admin/realms/{realm}/users` |
| Buscar usuario | `GET /admin/realms/{realm}/users` |
| Atualizar usuario | `PUT /admin/realms/{realm}/users/{id}` |
| Excluir usuario | `DELETE /admin/realms/{realm}/users/{id}` |
| Definir senha | `PUT /admin/realms/{realm}/users/{id}/reset-password` |
| Atribuir role | `POST /admin/realms/{realm}/users/{id}/role-mappings/realm` |
| Login (token) | `POST /realms/{realm}/protocol/openid-connect/token` |
| Logout (revoke) | `POST /realms/{realm}/protocol/openid-connect/logout` |
| Listar sessoes | `GET /admin/realms/{realm}/users/{id}/sessions` |

**Config atual:**
- URL: `http://localhost:8081`
- Realm: `safralogic-realm`
- Client: `safralogic-client`

### 8.2 Evolution API (WhatsApp)

**Proposito:** Envio e recebimento de mensagens WhatsApp

| Operacao | Endpoint Evolution API |
|----------|----------------------|
| Criar instancia | `POST /instance/create` |
| Obter QR Code | `GET /{instance}/qrcode` |
| Status conexao | `GET /{instance}/status` |
| Enviar texto | `POST /{instance}/send-text` |
| Enviar midia | `POST /{instance}/send-media` |
| Enviar botoes | `POST /{instance}/send-buttons` |
| Enviar lista | `POST /{instance}/send-list` |
| Enviar poll | `POST /{instance}/send-poll` |
| Desconectar | `DELETE /{instance}/disconnect` |

**Webhooks recebidos:**
- `messages.upsert` - Nova mensagem recebida
- `messages.update` - Status atualizado (delivered, read)
- `connection.update` - Mudanca de status da conexao

### 8.3 Agendor CRM

**Proposito:** Sincronizacao de contatos

| Operacao | Descricao |
|----------|-----------|
| Listar deals/contatos | Buscar contatos ativos no CRM |
| Sincronizar | Importar novos contatos para o sistema |
| Criar job | Registrar interacoes no CRM |

### 8.4 Email (SMTP)

**Proposito:** Notificacoes do sistema

| Email | Trigger |
|-------|---------|
| Welcome | Criacao de usuario (envia senha temporaria) |
| Recovery Code | Solicitacao de recuperacao de senha |
| Password Changed | Confirmacao de alteracao de senha |

**Config atual:**
- SMTP: `smtp.gmail.com:587`
- TLS habilitado
- App Password configurado

---

## 9. Estado Atual vs Necessario

### 9.1 Implementado (Backend)

| Modulo | Status | Detalhes |
|--------|--------|----------|
| User Entity | Completo | JPA Entity com id, username, email, keycloakId, firstName, lastName |
| User CRUD | Parcial | Apenas criacao (POST /api/v1/users) |
| Keycloak Sync | Completo | Criacao + rollback + password management |
| Email Service | Completo | Welcome, Recovery, PasswordChanged strategies |
| Security Config | Completo | OAuth2 Resource Server + JWT validation |
| Exception Handler | Completo | Global handler com i18n |
| Swagger/OpenAPI | Completo | Documentacao auto-gerada |

### 9.2 A Implementar (Backend)

| Modulo | Prioridade | Complexidade | Dependencias |
|--------|------------|--------------|--------------|
| **Auth endpoints** (login, logout, refresh) | CRITICA | Media | Keycloak |
| **User CRUD completo** (list, update, delete) | CRITICA | Media | Keycloak |
| **Profile module** | ALTA | Baixa | User |
| **Contact module** (CRUD + CSV import) | CRITICA | Alta | - |
| **Template module** | ALTA | Baixa | - |
| **Campaign module** (CRUD + lifecycle) | CRITICA | Muito Alta | Contact, Instance, Template |
| **Instance module** (CRUD + Evolution API) | CRITICA | Alta | Evolution API |
| **Engagement module** (chat + webhooks) | CRITICA | Muito Alta | Instance, Contact, Evolution API |
| **Messaging engine** (fila de envio) | CRITICA | Muito Alta | Instance, Campaign, Evolution API |
| **Integration module** (Agendor CRM) | MEDIA | Alta | Contact, API Externa |
| **Webhook receiver** | ALTA | Media | Instance, Engagement |

### 9.3 Ordem de Implementacao Sugerida

```
Fase 1 - Fundacao (AUTH + USERS)
├── 1.1 Auth endpoints (login/logout/refresh via Keycloak)
├── 1.2 RBAC middleware (@PreAuthorize)
├── 1.3 User CRUD completo (list, update, delete)
└── 1.4 Profile module

Fase 2 - Dados Core (CONTACTS + TEMPLATES)
├── 2.1 Contact entity + CRUD
├── 2.2 Contact CSV import (async)
├── 2.3 Contact search + filters
└── 2.4 Template CRUD

Fase 3 - WhatsApp (INSTANCES + MESSAGING)
├── 3.1 Instance CRUD + Evolution API integration
├── 3.2 QR Code + connection management
├── 3.3 Webhook receiver (messages, status, connection)
└── 3.4 Message sending engine (text, media)

Fase 4 - Campanhas (CAMPAIGN)
├── 4.1 Campaign CRUD
├── 4.2 Campaign lifecycle (state machine)
├── 4.3 Campaign send engine (async queue)
├── 4.4 Variable substitution
└── 4.5 Stats + reports

Fase 5 - Engajamento (ENGAGEMENT)
├── 5.1 Conversation management
├── 5.2 Message history
├── 5.3 Agent assignment (multi-agent)
├── 5.4 Reply from chat
└── 5.5 SLA tracking

Fase 6 - Integracoes (INTEGRATION)
├── 6.1 Integration framework
├── 6.2 Agendor CRM sync
└── 6.3 Sync logs
```

---

## 10. Plano de Modulos (Estrutura DDD)

Cada modulo deve seguir a mesma estrutura ja estabelecida no modulo `user`:

```
/modules/{modulo}/
├── api/
│   ├── controller/
│   │   └── {Modulo}Controller.java        # REST endpoints
│   ├── dto/
│   │   ├── request/
│   │   │   ├── Create{Modulo}Request.java  # DTO de criacao
│   │   │   └── Update{Modulo}Request.java  # DTO de atualizacao
│   │   └── response/
│   │       └── {Modulo}Response.java       # DTO de resposta
│   └── mapper/
│       └── {Modulo}Mapper.java             # MapStruct mapper
│
├── application/
│   ├── service/
│   │   ├── {Modulo}Creator.java            # Criacao
│   │   ├── {Modulo}Updater.java            # Atualizacao
│   │   └── {Modulo}Finder.java             # Consultas
│   ├── orchestrator/                       # Fluxos complexos
│   └── validator/
│       └── {Modulo}Validator.java          # Validacoes de negocio
│
├── domain/
│   ├── entity/
│   │   └── {Modulo}.java                   # JPA Entity
│   ├── enums/
│   │   └── {Modulo}Status.java             # Enums de status
│   ├── port/                               # Interfaces (Clean Architecture)
│   ├── service/                            # Domain services
│   └── exception/
│       └── {Modulo}Exception.java          # Exceptions de dominio
│
└── infrastructure/
    ├── repository/
    │   ├── {Modulo}Repository.java         # Spring Data JPA
    │   └── adapter/                        # Port implementations
    └── external/                           # Integracoes externas
```

### 10.1 Classes por Modulo

**Modulo Campaign (estimativa):**
- `CampaignController.java`
- `CreateCampaignRequest.java`, `UpdateCampaignRequest.java`, `CampaignResponse.java`
- `CampaignMapper.java`
- `CampaignCreator.java`, `CampaignSender.java`, `CampaignFinder.java`
- `SendCampaignOrchestrator.java`
- `CampaignValidator.java`
- `Campaign.java` (Entity)
- `CampaignContact.java` (Entity)
- `CampaignStatus.java` (Enum)
- `CampaignRepository.java`, `CampaignContactRepository.java`
- `CampaignStateMachine.java`
- `MessageQueueService.java`

**Modulo Contact (estimativa):**
- `ContactController.java`
- `CreateContactRequest.java`, `UpdateContactRequest.java`, `ContactResponse.java`, `ImportContactsRequest.java`
- `ContactMapper.java`
- `ContactCreator.java`, `ContactFinder.java`, `CsvImportService.java`
- `ContactValidator.java`, `PhoneValidator.java`
- `Contact.java` (Entity)
- `ContactStatus.java` (Enum)
- `ContactRepository.java`

**Modulo Instance (estimativa):**
- `InstanceController.java`
- `CreateInstanceRequest.java`, `InstanceResponse.java`
- `InstanceMapper.java`
- `InstanceCreator.java`, `InstanceFinder.java`
- `Instance.java` (Entity)
- `InstanceStatus.java` (Enum)
- `InstanceRepository.java`
- `EvolutionApiClient.java` (HTTP Client para Evolution API)

**Modulo Engagement (estimativa):**
- `EngagementController.java`
- `ConversationResponse.java`, `MessageResponse.java`, `SendMessageRequest.java`, `OverviewResponse.java`
- `ConversationMapper.java`, `MessageMapper.java`
- `ConversationFinder.java`, `MessageSender.java`, `AgentAssigner.java`
- `Conversation.java` (Entity), `Message.java` (Entity)
- `ConversationStatus.java`, `MessageDirection.java`, `MessageStatus.java` (Enums)
- `ConversationRepository.java`, `MessageRepository.java`
- `WebhookController.java` (recebe eventos da Evolution API)
- `WebhookProcessor.java`

---

## 11. Glossario

| Termo | Definicao |
|-------|-----------|
| **Campanha** | Envio de mensagens em massa para um grupo de contatos via WhatsApp |
| **Instancia** | Uma conexao ativa com o WhatsApp via Evolution API (representa um numero) |
| **Template** | Modelo reutilizavel de mensagem com variaveis substituiveis |
| **Engajamento** | Centro de atendimento em tempo real para conversas recebidas |
| **Peek Logic** | Logica que permite visualizar conversa sem marca-la como respondida |
| **Multi-Agent** | Sistema de atribuicao de conversas a multiplos atendentes |
| **SLA** | Indicador visual do tempo de espera de um cliente por resposta |
| **Evolution API** | API de terceiros para integracao com WhatsApp |
| **Agendor** | CRM brasileiro para gestao de vendas e contatos |
| **Rotacao de Instancias** | Distribuicao do envio entre multiplas instancias WhatsApp para evitar bloqueio |

---

> **Nota:** Este documento deve ser revisado e atualizado conforme o desenvolvimento avanca. Cada modulo deve ter testes unitarios e de integracao antes de ser considerado completo.
