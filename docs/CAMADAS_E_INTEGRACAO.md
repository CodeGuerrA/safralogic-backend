# Best Whip Connect - Guia Completo de Camadas e Integração Frontend ↔ Backend

## Visão Geral

```
┌─────────────────────────────────────────────────────────────────┐
│                        FRONTEND (Vite)                          │
│  View → Controller → Handler → Service → Repository → ApiService│
│                                                    ↓            │
│                                              fetch(/api/v1/...) │
└────────────────────────────────────────────────────┬────────────┘
                                                     │ HTTP
┌────────────────────────────────────────────────────▼────────────┐
│                   BACKEND (Spring Boot)                          │
│  Controller → Facade → Service/Orchestrator → Port ← Adapter    │
│                                                 ↓               │
│                                    Keycloak / PostgreSQL / Redis │
└─────────────────────────────────────────────────────────────────┘
```

---

## PARTE 1: CAMADAS DO FRONTEND

### 1. Views (HTML)

Arquivos HTML puros em `src/view/`. Cada página é uma view.

| Arquivo | Página |
|---------|--------|
| `index.html` (raiz) | Login |
| `engagement.html` | Dashboard principal |
| `campaigns.html` | Gestão de campanhas |
| `contacts.html` | Gestão de contatos |
| `instances.html` | Instâncias WhatsApp |
| `integrations.html` | Integrações |
| `profile.html` | Perfil do usuário |
| `administration.html` | Painel admin |

---

### 2. Controllers (`src/controllers/`)

**O que fazem:** Orquestram a página. Inicializam a view, carregam dados, configuram eventos.

Todos estendem `BaseController` que tem o ciclo de vida:

```
init() → requiresAuth() → renderView() → loadData() → renderContent() → setupEvents() → afterInit()
```

| Controller | O que faz |
|-----------|-----------|
| `LoginController` | Captura form de login, chama `AuthService.login()` |
| `EngagementController` | Dashboard, métricas, atividades recentes |
| `CampaignsController` | Lista campanhas, dispara envio |
| `ContactsController` | Lista contatos, importação/exportação CSV |
| `InstancesController` | Gerencia instâncias WhatsApp (conectar, QR code) |
| `ProfileController` | Edição de perfil, troca de senha |
| `AdministrationController` | CRUD de usuários (só admin) |

**Exemplo de fluxo no LoginController:**
```javascript
// setupEvents() registra o listener do form
form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const user = await authService.login(username, password, rememberMe);
    window.location.href = 'src/view/engagement.html';
});
```

---

### 3. Handlers (`src/handlers/`)

**O que fazem:** Manipulação de DOM específica. Recebem eventos do Controller e delegam lógica para Services.

| Handler | Responsabilidade |
|---------|-----------------|
| `CampaignFormHandler` | Formulário de campanha (validação, preview, envio) |
| `CampaignHistoryHandler` | Histórico de campanhas |
| `ContactTableHandler` | Tabela de contatos (filtros, paginação) |
| `ContactActionHandler` | Ações em contatos (editar, deletar) |
| `InstanceCardHandler` | Cards de instâncias WhatsApp |
| `InstanceStateManager` | Estado de conexão das instâncias |
| `NewInstanceHandler` | Criação de nova instância |

**Diferença entre Controller e Handler:**
- Controller = orquestra a **página inteira**
- Handler = gerencia um **componente específico** dentro da página

---

### 4. Services (`src/services/`) ⭐ CAMADA MAIS IMPORTANTE

**O que fazem:** Contêm a lógica de negócio e fazem as chamadas HTTP ao backend. Esta é a camada que conecta frontend ao backend.

#### 4.1 ApiService (Base HTTP)

Todos os outros services usam este para fazer requisições:

```javascript
class ApiService {
    static async get(endpoint, options)
    static async post(endpoint, data, options)
    static async put(endpoint, data, options)
    static async delete(endpoint, options)
    static async patch(endpoint, data, options)
}
```

**O que ele faz automaticamente:**
- Monta a URL: `ENV.API_BASE_URL + endpoint` → ex: `/api/v1/auth/login`
- Adiciona header `Authorization: Bearer {accessToken}`
- Adiciona token CSRF
- Retry automático (3 tentativas com backoff)
- Timeout de 30s
- Se recebe 401 → faz logout automático

#### 4.2 AuthService (Autenticação)

```javascript
// LOGIN
await authService.login(username, password, rememberMe)
// Internamente faz:
//   POST /api/v1/auth/login  { username, password }
//   Recebe: { isSuccess, accessToken, refreshToken, expiresIn }
//   Armazena tokens, cria sessão, redireciona

// LOGOUT
authService.logout()
// Limpa tokens, stores, sessão, redireciona para login

// VERIFICAÇÕES
authService.isAuthenticated()   // true/false
authService.getUser()           // objeto do usuário
authService.hasRole('admin')    // verifica role
```

#### 4.3 TokenService (Gestão de Tokens)

```javascript
tokenService.getAccessToken()       // token atual
tokenService.getRefreshToken()      // refresh token

tokenService.refreshAccessToken()
// Internamente faz:
//   POST /api/v1/auth/refresh-token  { refreshToken }
//   Recebe novos tokens e atualiza storage

tokenService.isExpired(token)       // verifica expiração
tokenService.startExpirationCheck() // verifica a cada 60s
```

#### 4.4 ProfileService (Perfil)

```javascript
profileService.updateProfile(updates)
// PUT /api/v1/profile  { name, email, avatar }

profileService.changePassword(currentPassword, newPassword)
// POST /api/v1/profile/change-password  { currentPassword, newPassword }

profileService.getCurrentUser()   // lê do AuthStore
```

#### 4.5 EvolutionService (WhatsApp)

```javascript
evolutionService.sendTextMessage(instanceId, number, text)
// POST /api/v1/evolution/{instanceId}/send-text  { number, text }

evolutionService.sendMediaMessage(instanceId, number, media, caption)
// POST /api/v1/evolution/{instanceId}/send-media  { number, media, caption }

evolutionService.sendCampaign(campaignData)
// POST /api/v1/evolution/campaign/send  { contacts[], message, type }

evolutionService.getInstanceStatus(instanceName)
evolutionService.getQRCode(instanceName)
```

#### 4.6 CampaignService (Campanhas)

```javascript
campaignService.validateCampaign(data)  // validação local
campaignService.sendCampaign(data, onProgress)
// Processa variáveis {{name}}, {{phone}}, etc.
// Delega para EvolutionService
```

#### 4.7 ContactService (Contatos)

```javascript
contactService.addContact(data)          // cria contato
contactService.updateContact(id, data)   // atualiza
contactService.deleteContact(id)         // remove
contactService.getContacts(filters)      // lista com filtros
contactService.importFromCSV(file)       // importa CSV
contactService.exportToCSV(filters)      // exporta CSV
```

#### 4.8 InstanceService (Instâncias)

```javascript
instanceService.connect(name)        // conecta instância
instanceService.disconnect(name)     // desconecta
instanceService.getQRCode(name)      // obtém QR code
instanceService.checkStatus(name)    // verifica status
```

#### 4.9 SessionManager (Sessão)

```javascript
sessionManager.startMonitoring(onTimeout)  // monitora atividade
sessionManager.startTimeout()              // inicia countdown (1h)
sessionManager.resetTimeout()              // reseta em atividade do mouse/teclado
// Se 1h sem atividade → chama onTimeout → logout
```

#### 4.10 ValidationService (Validação)

```javascript
ValidationService.email(email)         // formato RFC 5322
ValidationService.username(username)   // comprimento e caracteres
ValidationService.password(password)   // força da senha
ValidationService.phone(phone)         // formato brasileiro
ValidationService.required(value)      // campo obrigatório
```

---

### 5. Repositories (`src/repositories/`)

**O que fazem:** Abstração de acesso a dados. Usam ApiService internamente.

Todos estendem `BaseRepository`:

```javascript
class BaseRepository {
    constructor(apiService, resourcePath)  // ex: '/contacts'

    findAll(params)             // GET /api/v1/contacts?params
    findById(id)                // GET /api/v1/contacts/{id}
    create(data)                // POST /api/v1/contacts
    update(id, data)            // PUT /api/v1/contacts/{id}
    delete(id)                  // DELETE /api/v1/contacts/{id}
    findPaginated(page, limit)  // GET com paginação
}
```

| Repository | Base Path | Métodos extras |
|-----------|-----------|----------------|
| `ContactRepository` | `/contacts` | `importFromCSV(file)`, `exportToCSV()`, `findByPhone()` |
| `CampaignRepository` | `/campaigns` | `send(id)`, `pause(id)`, `resume(id)`, `cancel(id)` |
| `InstanceRepository` | `/instances` | `connect(id)`, `disconnect(id)`, `getQRCode(name)` |

---

### 6. Stores (`src/stores/`) — Estado da Aplicação

**O que fazem:** Single Source of Truth. Guardam o estado e notificam quem estiver ouvindo.

| Store | Estado | Uso principal |
|-------|--------|---------------|
| `AuthStore` | `{ user, isAuthenticated, roles, permissions, sessionExpiry }` | Quem está logado |
| `UIStore` | `{ theme, sidebarOpen, notifications, modal }` | Estado da interface |
| `CampaignStore` | `{ campaigns, selectedCampaign, isLoading, filters }` | Campanhas carregadas |

**AuthStore é o mais importante:**
```javascript
authStore.setUser(user)         // após login
authStore.clearUser()           // após logout
authStore.getUser()             // dados do usuário
authStore.hasRole('admin')      // verifica role
authStore.hydrate()             // reconstrói estado a partir do JWT no boot
```

---

### 7. Adapters (`src/adapters/`)

**O que fazem:** Convertem dados entre formato da API e formato do domínio.

```javascript
// API retorna do Keycloak JWT:
{ sub: "abc-123", preferred_username: "carlos", realm_access: { roles: ["ADMIN"] } }

// UserAdapter.toDomain() converte para:
{ id: "abc-123", username: "carlos", role: "admin", permissions: ["all"] }
```

---

### 8. Utilitários

| Arquivo | O que faz |
|---------|-----------|
| `jwt.js` | Decodifica JWT do Keycloak, valida expiração |
| `sanitizer.js` | Sanitiza email, telefone, mensagens (previne XSS) |
| `csrf.js` | Gera e valida token CSRF |
| `rateLimiter.js` | Limita tentativas de login (5 tentativas, 15min bloqueio) |
| `SecureRandom.js` | Gera strings aleatórias seguras |

---

### 9. Bootstrap (`src/bootstrap.js`)

Ponto de entrada. Registra tudo no Container de DI:

```
1. Inicializa segurança (CSP, headers)
2. Inicializa error reporting
3. Inicializa TokenStorage (estratégia de armazenamento)
4. Registra todos os services no Container
5. Registra todos os stores
6. Registra repositories e factories
7. Hidrata estado de auth do JWT salvo
8. Expõe debug tools (só em dev)
```

---

## PARTE 2: CAMADAS DO BACKEND

### 1. Controllers (`modules/user/api/controller/`)

Recebem as requisições HTTP e delegam para Facades.

| Controller | Base Path | Endpoints |
|-----------|-----------|-----------|
| `AuthController` | `/api/v1/auth` | login, refresh-token, forgot-password, reset-password, logout |
| `UserController` | `/api/v1/users` | criar, deletar, atualizar email, definir senha, atribuir/remover role |

### 2. DTOs (`modules/user/api/dto/`)

**Request DTOs (o que o frontend envia):**

| DTO | Campos | Usado em |
|-----|--------|----------|
| `LoginRequest` | `username, password` | POST /auth/login |
| `RefreshTokenRequest` | `refreshToken` | POST /auth/refresh-token |
| `ForgotPasswordRequest` | `email` | POST /auth/forgot-password |
| `ResetPasswordRequest` | `email, code, newPassword` | POST /auth/reset-password |
| `CreateUserRequest` | `email, firstName, lastName` | POST /users |
| `UpdateEmailRequest` | `email` | PUT /users/{id}/email |
| `UserSetPasswordRequest` | `newPassword` | PUT /users/{id}/password |
| `AssignRoleRequest` | `role (ADMIN\|SUPERVISOR)` | PUT /users/{id}/role |

**Response DTOs (o que o backend retorna):**

| DTO | Campos | Retornado de |
|-----|--------|-------------|
| `LoginResponse` | `isSuccess, isPasswordChangeRequired, accessToken, refreshToken, expiresIn` | POST /auth/login, POST /auth/refresh-token |
| `UserResponse` | `id, username, firstName, lastName, email` | POST /users, PUT /users/{id}/email |

### 3. Facades (`modules/user/application/facade/`)

**O que fazem:** Orquestram os use cases. O Controller chama a Facade, que coordena Services.

```
AuthFacade:
  ├─ login(username, password)       → UserAuthenticator → KeycloakAuthAdapter
  ├─ refreshToken(refreshToken)      → UserTokenRefresher → KeycloakTokenRefresher
  ├─ forgotPassword(email)           → PasswordRecoveryGenerationService
  ├─ resetPassword(email, code, pw)  → PasswordRecoveryValidationService
  └─ logout(refreshToken)            → UserLogout → KeycloakLogout

UserModuleFacade:
  ├─ createUser(request)             → SaveUserOrchestrator
  ├─ deleteUser(keycloakId)          → DeleteUserOrchestrator
  ├─ updateEmail(keycloakId, email)  → UpdateUserOrchestrator
  ├─ setPassword(keycloakId, pw)     → UserPermanentPasswordSetter
  ├─ assignRole(keycloakId, role)    → UserRoleAssigner
  └─ removeRole(keycloakId, role)    → UserRoleRemover
```

### 4. Services (`modules/user/application/service/`)

**O que fazem:** Lógica de negócio pura. Cada service faz UMA coisa.

| Service | Responsabilidade |
|---------|-----------------|
| `UserAuthenticator` | Autentica via Keycloak |
| `UserTokenRefresher` | Renova tokens via Keycloak |
| `UserLogout` | Invalida tokens |
| `UserCreator` | Prepara dados para criar usuário |
| `UserDeleter` | Prepara dados para deletar |
| `UserEmailUpdateService` | Atualiza email (Keycloak + DB) |
| `UserPermanentPasswordSetter` | Define senha permanente |
| `UserRoleAssigner` / `UserRoleRemover` | Gerencia roles |
| `PasswordRecoveryGenerationService` | Gera código de 6 dígitos, salva no Redis, envia email |
| `PasswordRecoveryValidationService` | Valida código e reseta senha |
| `UsernameGeneratorAppService` | Gera username a partir do nome |

### 5. Orchestrators (`modules/user/application/orchestrator/`)

**O que fazem:** Coordenam operações que envolvem múltiplos sistemas. Garantem rollback em caso de falha.

```
SaveUserOrchestrator (criar usuário):
  1. Cria no Keycloak → recebe keycloakId + senha temporária
  2. Salva no PostgreSQL com o keycloakId
  3. Envia email de boas-vindas (async)
  ⚠️ Se passo 2 falha → rollback no Keycloak (deleta o user criado)

DeleteUserOrchestrator (deletar usuário):
  1. Busca no banco
  2. Deleta do Keycloak
  3. Deleta do PostgreSQL

UpdateUserOrchestrator (atualizar email):
  1. Valida novo email
  2. Atualiza no Keycloak
  3. Atualiza no PostgreSQL
```

### 6. Domain / Ports (`modules/user/domain/`)

**O que fazem:** Definem as interfaces (contratos) que a infraestrutura deve implementar.

```
AuthPort (interface)
  ├─ authenticate(username, password) → AuthTokenResult
  ├─ refreshToken(refreshToken) → AuthTokenResult
  └─ logout(refreshToken)

IdentityProviderPort (interface)
  ├─ createUser(request) → response
  ├─ updateEmail(keycloakId, email)
  ├─ deleteUser(keycloakId)
  └─ setPassword(keycloakId, password)

UserSavePort, UserFindPort, UserDeletePort, UserUpdateEmailPort (interfaces)
  → Implementadas pelos repository adapters

NotificationPort (interface)
  → Implementada pelo email adapter
```

### 7. Infrastructure / Adapters (`modules/user/infrastructure/`)

**O que fazem:** Implementam os Ports. Conectam com sistemas externos.

```
Keycloak Adapters:
  ├─ KeycloakAuthAdapter        → implementa AuthPort
  ├─ KeycloakIdentityProviderAdapter → implementa IdentityProviderPort
  └─ KeycloakRoleAssignmentAdapter

Repository Adapters:
  ├─ UserPersistenceAdapter     → implementa UserSavePort, UserDeletePort
  ├─ UserQueryAdapter           → implementa UserFindPort
  └─ UserExistenceAdapter       → implementa UserExistencePort

Email Adapter:
  └─ EmailNotificationAdapter   → implementa NotificationPort

Redis Adapter:
  └─ RedisPasswordRecoveryCodeAdapter → implementa PasswordRecoveryCodePort
```

### 8. Security (`shared/config/security/`)

```
SecurityConfig:
  ├─ Endpoints públicos (sem auth): /auth/login, /auth/refresh-token, /auth/forgot-password, etc.
  ├─ Todos os outros endpoints: requerem JWT Bearer token
  ├─ CORS: permite localhost:5173 (dev) e localhost:3000 (Docker)
  └─ Sessions: STATELESS (sem sessão no servidor)

JwtAuthConverter:
  ├─ Extrai username de: preferred_username (claim do Keycloak)
  ├─ Extrai roles de: realm_access.roles
  └─ Adiciona prefixo ROLE_ para Spring Security
```

---

## PARTE 3: COMO CONECTAR FRONTEND ↔ BACKEND

### Fluxo Completo de uma Requisição

```
1. Usuário clica em "Login"
         ↓
2. LoginController captura o evento
         ↓
3. AuthService.login(username, password)
         ↓
4. ApiService.post('/auth/login', { username, password })
         ↓
5. fetch('http://localhost:8082/api/v1/auth/login', {
     method: 'POST',
     headers: {
       'Content-Type': 'application/json',
       'X-CSRF-Token': '...'
     },
     body: JSON.stringify({ username, password })
   })
         ↓
6. Backend: AuthController.login(LoginRequest)
         ↓
7. AuthFacade.login(username, password)
         ↓
8. UserAuthenticator → KeycloakAuthAdapter → Keycloak Token Endpoint
         ↓
9. Keycloak valida credenciais, retorna JWT tokens
         ↓
10. Backend retorna: LoginResponse {
      isSuccess: true,
      accessToken: "eyJhbG...",
      refreshToken: "eyJhbG...",
      expiresIn: 3600
    }
         ↓
11. Frontend: TokenStorage.setTokens(accessToken, refreshToken)
         ↓
12. Frontend: JWT.getUserData(accessToken) → extrai dados do Keycloak JWT
         ↓
13. Frontend: AuthStore.setUser(user) → atualiza estado
         ↓
14. Redirect → engagement.html
```

### Para Adicionar um Novo Endpoint

#### No Backend:

```java
// 1. Criar DTO de Request
public record CreateContactRequest(String name, String phone, String email) {}

// 2. Criar DTO de Response
public record ContactResponse(Long id, String name, String phone, String email) {}

// 3. Criar Controller
@RestController
@RequestMapping("/api/v1/contacts")
public class ContactController {

    @PostMapping
    public ResponseEntity<ContactResponse> create(@RequestBody @Valid CreateContactRequest request) {
        // delegar para facade/service
    }

    @GetMapping
    public ResponseEntity<List<ContactResponse>> list() {
        // ...
    }
}

// 4. Liberar ou proteger no SecurityConfig
// Se precisa de auth: não precisa fazer nada (padrão é protegido)
// Se é público: adicionar em requestMatchers(...).permitAll()
```

#### No Frontend:

```javascript
// 1. O Repository já existe (ContactRepository extends BaseRepository)
//    Ele já tem findAll, create, update, delete prontos
//    Só precisa que o backend tenha os endpoints correspondentes

// 2. O Service já existe (ContactService)
//    Ele já chama o repository

// 3. O Controller já existe (ContactsController)
//    Ele já chama o service

// Ou seja: basta implementar o backend e o frontend já funciona!
```

---

## PARTE 4: TODOS OS ENDPOINTS QUE O FRONTEND ESPERA

### Implementados no Backend ✅

| Método | Endpoint | Request | Response | Status |
|--------|----------|---------|----------|--------|
| POST | `/api/v1/auth/login` | `{ username, password }` | `{ isSuccess, accessToken, refreshToken, expiresIn }` | ✅ |
| POST | `/api/v1/auth/refresh-token` | `{ refreshToken }` | `{ accessToken, refreshToken, expiresIn }` | ✅ |
| POST | `/api/v1/auth/forgot-password` | `{ email }` | `void` | ✅ |
| POST | `/api/v1/auth/reset-password` | `{ email, code, newPassword }` | `void` | ✅ |
| POST | `/api/v1/auth/logout` | `{ refreshToken }` | `void` | ✅ |
| POST | `/api/v1/users` | `{ email, firstName, lastName }` | `{ id, username, firstName, lastName, email }` | ✅ |
| DELETE | `/api/v1/users/{id}` | — | `void` | ✅ |
| PUT | `/api/v1/users/{id}/email` | `{ email }` | `{ id, username, ... }` | ✅ |
| PUT | `/api/v1/users/{id}/password` | `{ newPassword }` | `void` | ✅ |
| PUT | `/api/v1/users/{id}/role` | `{ role }` | `void` | ✅ |
| DELETE | `/api/v1/users/{id}/role` | `{ role }` | `void` | ✅ |

### Ainda Não Implementados no Backend ❌

| Método | Endpoint | Módulo | Prioridade |
|--------|----------|--------|------------|
| GET | `/api/v1/contacts` | Contatos | Alta |
| POST | `/api/v1/contacts` | Contatos | Alta |
| PUT | `/api/v1/contacts/{id}` | Contatos | Alta |
| DELETE | `/api/v1/contacts/{id}` | Contatos | Alta |
| POST | `/api/v1/contacts/import` | Contatos | Média |
| GET | `/api/v1/contacts/export` | Contatos | Média |
| GET | `/api/v1/campaigns` | Campanhas | Alta |
| POST | `/api/v1/campaigns` | Campanhas | Alta |
| PUT | `/api/v1/campaigns/{id}` | Campanhas | Alta |
| DELETE | `/api/v1/campaigns/{id}` | Campanhas | Média |
| POST | `/api/v1/campaigns/{id}/send` | Campanhas | Alta |
| POST | `/api/v1/campaigns/{id}/pause` | Campanhas | Baixa |
| POST | `/api/v1/campaigns/{id}/resume` | Campanhas | Baixa |
| POST | `/api/v1/campaigns/{id}/cancel` | Campanhas | Baixa |
| GET | `/api/v1/instances` | Instâncias | Alta |
| POST | `/api/v1/instances` | Instâncias | Alta |
| POST | `/api/v1/instances/{name}/connect` | Instâncias | Alta |
| POST | `/api/v1/instances/{name}/disconnect` | Instâncias | Alta |
| GET | `/api/v1/instances/{name}/qrcode` | Instâncias | Alta |
| GET | `/api/v1/instances/{name}/status` | Instâncias | Alta |
| GET | `/api/v1/profile` | Perfil | Média |
| PUT | `/api/v1/profile` | Perfil | Média |
| POST | `/api/v1/profile/change-password` | Perfil | Média |
| GET | `/api/v1/dashboard/metrics` | Dashboard | Média |
| GET | `/api/v1/dashboard/chart` | Dashboard | Baixa |
| GET | `/api/v1/dashboard/activity` | Dashboard | Baixa |
| POST | `/api/v1/evolution/campaign/send` | Evolution Proxy | Alta |
| POST | `/api/v1/evolution/{instanceId}/send-text` | Evolution Proxy | Alta |
| POST | `/api/v1/evolution/{instanceId}/send-media` | Evolution Proxy | Média |

---

## PARTE 5: DIAGRAMA DE DEPENDÊNCIAS

```
                    ┌──────────────┐
                    │   Browser    │
                    └──────┬───────┘
                           │
                    ┌──────▼───────┐
                    │     View     │  HTML + CSS + Bootstrap
                    │  (*.html)    │
                    └──────┬───────┘
                           │ eventos DOM
                    ┌──────▼───────┐
                    │  Controller  │  Orquestra a página
                    │              │  Usa: Services, Stores, Handlers
                    └──────┬───────┘
                           │
                    ┌──────▼───────┐
                    │   Handler    │  Manipula componentes DOM
                    │              │  Delega lógica para Services
                    └──────┬───────┘
                           │
                    ┌──────▼───────┐
                    │   Service    │  Lógica de negócio
                    │              │  Chama Repository ou ApiService
                    └──────┬───────┘
                           │
              ┌────────────┼────────────┐
              │            │            │
       ┌──────▼──────┐ ┌──▼──┐  ┌──────▼──────┐
       │ Repository   │ │Store│  │   Adapter   │
       │ (CRUD)       │ │     │  │ (conversão) │
       └──────┬───────┘ └─────┘  └─────────────┘
              │
       ┌──────▼───────┐
       │  ApiService   │  fetch() com auth, retry, timeout
       │  (HTTP)       │
       └──────┬───────┘
              │ HTTP Request
══════════════╪═══════════════════════════════════
              │ BACKEND
       ┌──────▼───────┐
       │  Controller   │  @RestController, valida request
       └──────┬───────┘
              │
       ┌──────▼───────┐
       │   Facade      │  Orquestra use case
       └──────┬───────┘
              │
       ┌──────▼───────┐
       │   Service     │  Lógica de negócio
       │ / Orchestrator│  (Orchestrator = multi-sistema com rollback)
       └──────┬───────┘
              │
       ┌──────▼───────┐
       │    Port       │  Interface (contrato)
       └──────┬───────┘
              │
       ┌──────▼───────┐
       │   Adapter     │  Implementação real
       └──────┬───────┘
              │
    ┌─────────┼──────────┬────────────┐
    │         │          │            │
┌───▼──┐ ┌───▼────┐ ┌───▼──┐  ┌─────▼────┐
│Keyclk│ │PostgreSQL│ │Redis │  │  Email   │
│(Auth)│ │  (DB)   │ │(Cache)│  │  (SMTP)  │
└──────┘ └────────┘  └──────┘  └──────────┘
```

---

## PARTE 6: COMO CRIAR UM MÓDULO NOVO (Passo a Passo)

### Exemplo: Módulo de Contatos

#### Backend:

```
1. Criar entity: Contact (JPA Entity com campos: id, name, phone, email, userId)
2. Criar repository: ContactRepository (Spring Data JPA)
3. Criar DTOs: CreateContactRequest, ContactResponse
4. Criar service: ContactService (CRUD + validação)
5. Criar controller: ContactController (@RequestMapping("/api/v1/contacts"))
6. Não precisa alterar SecurityConfig (já protege tudo por padrão)
```

#### Frontend:

```
Já está pronto! O ContactRepository, ContactService e ContactsController
já existem e já chamam os endpoints corretos.

Quando o backend tiver os endpoints, o frontend funciona automaticamente.
A única coisa que muda é: desativar ENABLE_MOCK_DATA=false
para parar de usar dados mock e começar a usar dados reais.
```

---

## PARTE 7: REFERÊNCIA RÁPIDA

### Configuração de URLs

| Ambiente | Frontend | Backend | Keycloak |
|----------|----------|---------|----------|
| Dev | `localhost:5173` | `localhost:8082` | `localhost:8081` |
| Docker | `localhost:3000` | `safralogic-backend:8082` | `safralogic-keycloak:8081` |
| Produção | `seudominio.com` | `api.seudominio.com` | `auth.seudominio.com` |

### Headers que o Frontend Envia

```
Content-Type: application/json
Authorization: Bearer eyJhbGciOiJSUzI1NiIs...  (JWT do Keycloak)
X-CSRF-Token: abc123...
```

### Códigos HTTP que o Frontend Trata

| Código | Significado | Ação do Frontend |
|--------|------------|-----------------|
| 200 | Sucesso | Processa resposta |
| 201 | Criado | Processa resposta |
| 204 | Sem conteúdo | Sucesso sem body |
| 400 | Dados inválidos | Mostra erro de validação |
| 401 | Não autenticado | Faz logout automático |
| 403 | Sem permissão | Mostra "Acesso negado" |
| 404 | Não encontrado | Mostra erro |
| 428 | Troca de senha obrigatória | Redireciona para troca |
| 429 | Rate limit | Mostra "Aguarde" |
| 500 | Erro servidor | Mostra erro genérico, faz retry |

### JWT do Keycloak — Claims Usados

```json
{
  "sub": "uuid-do-usuario",
  "preferred_username": "carlos.neto",
  "email": "carlos@safralogic.com",
  "name": "Carlos Neto",
  "realm_access": {
    "roles": ["ADMIN", "SUPERVISOR"]
  },
  "exp": 1707350400,
  "iat": 1707346800
}
```

O frontend extrai esses campos em `JWT.getUserData()` para montar o objeto do usuário.
