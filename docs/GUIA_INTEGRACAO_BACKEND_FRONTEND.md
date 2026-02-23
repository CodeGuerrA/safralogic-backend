# Guia de Integracao Backend x Frontend - Best Whip Connect

> Guia passo a passo para conectar cada endpoint do backend ao frontend.
> Escrito para quem nunca fez isso antes.

---

## Indice

1. [Como funciona a comunicacao](#1-como-funciona-a-comunicacao)
2. [Configuracao do Proxy (ja feita)](#2-configuracao-do-proxy-ja-feita)
3. [Como fazer uma chamada ao backend](#3-como-fazer-uma-chamada-ao-backend)
4. [Endpoints disponiveis e como integrar cada um](#4-endpoints-disponiveis-e-como-integrar-cada-um)
   - [LOGIN (ja integrado)](#41-login-ja-integrado)
   - [REFRESH TOKEN (ja integrado)](#42-refresh-token-ja-integrado)
   - [LOGOUT](#43-logout)
   - [ESQUECI MINHA SENHA](#44-esqueci-minha-senha)
   - [RESETAR SENHA](#45-resetar-senha)
   - [CRIAR USUARIO](#46-criar-usuario)
   - [DELETAR USUARIO](#47-deletar-usuario)
   - [ATUALIZAR EMAIL](#48-atualizar-email)
   - [DEFINIR SENHA PERMANENTE](#49-definir-senha-permanente)
   - [ATRIBUIR ROLE](#410-atribuir-role)
   - [REMOVER ROLE](#411-remover-role)
5. [Regras importantes](#5-regras-importantes)
6. [Checklist de integracao](#6-checklist-de-integracao)
7. [Erros comuns e como resolver](#7-erros-comuns-e-como-resolver)

---

## 1. Como funciona a comunicacao

```
+-------------------+         +-------------------+         +-------------------+
|                   |  HTTP   |                   |  HTTP   |                   |
|     FRONTEND      | ------> |     BACKEND       | ------> |     KEYCLOAK      |
|  (Vite :5173)     |         |  (Spring :8082)   |         |     (:8081)       |
|                   | <------ |                   | <------ |                   |
+-------------------+   JSON  +-------------------+   JWT   +-------------------+
```

**Explicacao simples:**
- O **frontend** (seu navegador) envia dados em formato JSON para o **backend**
- O **backend** processa, fala com o **Keycloak** (autenticacao) e o **PostgreSQL** (banco de dados)
- O **backend** devolve uma resposta JSON para o frontend
- O **proxy do Vite** faz com que `/api` no frontend va direto para `http://localhost:8082`
- Isso evita problemas de CORS (erro de "origem cruzada")

**Fluxo de autenticacao:**
1. Voce digita usuario e senha no frontend
2. Frontend envia `POST /api/v1/auth/login` com `{ username, password }`
3. Backend valida no Keycloak e retorna tokens JWT
4. Frontend guarda os tokens e usa em TODAS as proximas requisicoes
5. Quando o token expira, o frontend usa o refresh token para pegar um novo

---

## 2. Configuracao do Proxy (ja feita)

O proxy ja esta configurado. Aqui esta como ele funciona:

**Arquivo:** `safralogic-frontend/config/vite.config.js`

```javascript
server: {
  port: 5173,
  proxy: {
    '/api': {
      target: 'http://localhost:8082',  // Redireciona para o backend
      changeOrigin: true,
      secure: false,
    },
  },
},
```

**O que isso significa:**
- Qualquer chamada que comeca com `/api` no frontend e redirecionada para `http://localhost:8082`
- Exemplo: `fetch('/api/v1/auth/login')` no frontend vai para `http://localhost:8082/api/v1/auth/login`
- Voce NAO precisa colocar `http://localhost:8082` no codigo do frontend

**Arquivo:** `safralogic-frontend/.env`

```env
VITE_API_BASE_URL=/api/v1
VITE_ENABLE_MOCK_AUTH=false   # false = usa backend real
```

> **IMPORTANTE:** `VITE_ENABLE_MOCK_AUTH=false` faz o frontend usar o backend real.
> Se mudar para `true`, ele usa dados falsos locais (bom para trabalhar sem backend rodando).

---

## 3. Como fazer uma chamada ao backend

O frontend tem um servico pronto chamado `ApiService`. Voce **sempre** usa ele para falar com o backend.

### 3.1 Importar o ApiService

```javascript
import { ApiService } from '../services/ApiService.js';
```

### 3.2 Metodos disponiveis

| Metodo | Quando usar | Exemplo |
|--------|------------|---------|
| `ApiService.get(endpoint)` | Buscar dados | Listar usuarios |
| `ApiService.post(endpoint, dados)` | Enviar/Criar dados | Login, criar usuario |
| `ApiService.put(endpoint, dados)` | Atualizar dados inteiros | Atualizar email |
| `ApiService.patch(endpoint, dados)` | Atualizar dados parciais | Atualizar um campo |
| `ApiService.delete(endpoint)` | Deletar dados | Remover usuario |

### 3.3 Exemplo basico completo

```javascript
import { ApiService } from '../services/ApiService.js';

// EXEMPLO: Criar um usuario
async function criarUsuario() {
  try {
    // 1. Monta os dados que o backend espera
    const dados = {
      firstName: 'Carlos',
      lastName: 'Neto',
      email: 'carlos@safralogic.com'
    };

    // 2. Faz a chamada (POST porque esta CRIANDO algo)
    const resposta = await ApiService.post('/users', dados);

    // 3. Usa a resposta
    console.log('Usuario criado!', resposta);
    // resposta = { id: "abc-123", username: "carlos.neto", firstName: "Carlos", ... }

  } catch (erro) {
    // 4. Trata o erro
    console.error('Erro ao criar usuario:', erro.message);
    // erro.status = 409 se email ja existe
    // erro.status = 400 se dados invalidos
  }
}
```

### 3.4 Como o token e enviado automaticamente

Voce **NAO precisa** se preocupar com o token. O `ApiService` ja faz isso:

```javascript
// Dentro do ApiService (voce nao precisa mexer nisso):
if (!skipAuth) {
  const token = TokenStorage.getAccessToken();
  if (token) {
    requestOptions.headers['Authorization'] = `Bearer ${token}`;
  }
}
```

Ou seja: depois que o usuario faz login, TODAS as chamadas ja enviam o token automaticamente.

### 3.5 Opcoes extras

```javascript
// Pular autenticacao (para endpoints publicos como login)
await ApiService.post('/auth/login', dados, { skipAuth: true });

// Enviar query parameters (ex: ?page=1&size=10)
await ApiService.get('/users', { params: { page: 1, size: 10 } });

// Enviar FormData (upload de arquivos)
const formData = new FormData();
formData.append('file', arquivo);
await ApiService.post('/upload', formData, { skipJsonStringify: true });
```

---

## 4. Endpoints disponiveis e como integrar cada um

Abaixo esta CADA endpoint do backend com:
- O que ele faz
- O que enviar
- O que ele retorna
- Codigo pronto para copiar no frontend
- Se precisa de autenticacao ou nao

---

### 4.1 LOGIN (ja integrado)

| Item | Valor |
|------|-------|
| **Endpoint** | `POST /api/v1/auth/login` |
| **Requer token?** | NAO (publico) |
| **Arquivo backend** | `AuthController.java` |
| **Arquivo frontend** | `AuthService.js` |
| **Status** | JA INTEGRADO |

**O que enviar:**
```json
{
  "username": "carlos.neto",
  "password": "224046Cn$"
}
```

**O que retorna (sucesso - 200):**
```json
{
  "isSuccess": true,
  "isPasswordChangeRequired": false,
  "accessToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6...",
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6...",
  "expiresIn": 3600
}
```

**O que retorna (senha precisa trocar - 428):**
```json
{
  "isSuccess": false,
  "isPasswordChangeRequired": true,
  "accessToken": null,
  "refreshToken": null,
  "expiresIn": null
}
```

**O que retorna (credenciais erradas - 401):**
Erro generico de nao autorizado.

> Este endpoint ja esta funcionando. Nao precisa mexer.

---

### 4.2 REFRESH TOKEN (ja integrado)

| Item | Valor |
|------|-------|
| **Endpoint** | `POST /api/v1/auth/refresh-token` |
| **Requer token?** | NAO (publico) |
| **Arquivo backend** | `AuthController.java` |
| **Arquivo frontend** | `TokenService.js` |
| **Status** | JA INTEGRADO |

**O que enviar:**
```json
{
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6..."
}
```

**O que retorna (sucesso - 200):**
```json
{
  "isSuccess": true,
  "isPasswordChangeRequired": false,
  "accessToken": "NOVO_TOKEN_AQUI",
  "refreshToken": "NOVO_REFRESH_AQUI",
  "expiresIn": 3600
}
```

> O `TokenService` ja verifica a cada 60 segundos se o token expirou e renova automaticamente.

---

### 4.3 LOGOUT

| Item | Valor |
|------|-------|
| **Endpoint** | `POST /api/v1/auth/logout` |
| **Requer token?** | SIM (Bearer token no header) |
| **Arquivo backend** | `AuthController.java` |
| **Arquivo frontend** | `AuthService.js` (precisa atualizar) |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "refreshToken": "eyJhbGciOiJSUzI1NiIsInR5cCI6..."
}
```

**O que retorna:** 200 OK (sem corpo)

**Como integrar:**

Abra `src/services/AuthService.js` e altere o metodo `logout()`:

```javascript
// ANTES (atual - so limpa local):
logout(redirect = true) {
  try {
    // ... limpa tudo localmente
  } catch (error) { ... }
}

// DEPOIS (com chamada ao backend):
async logout(redirect = true) {
  try {
    const user = authStore.user;

    if (user) {
      logger.event('user.logout', { userId: user.id });
    }

    // NOVO: Invalida o refresh token no backend
    const refreshToken = tokenService.getRefreshToken();
    if (refreshToken && !ENV.FEATURES.ENABLE_MOCK_AUTH) {
      try {
        await ApiService.post('/auth/logout', { refreshToken });
      } catch (e) {
        // Se falhar, continua o logout local mesmo assim
        logger.warn('Backend logout failed', { error: e.message });
      }
    }

    // Limpa tudo localmente (como ja fazia)
    authStore.clearUser();
    tokenService.clearTokens();
    profileService.clearUser();
    CSRFProtection.clearToken();
    sessionManager.clearTimeout();
    errorReporter.setUser(null);

    if (redirect) {
      this.redirectToLogin();
    }
  } catch (error) {
    logger.error('Logout error', { error: error.message });
    if (redirect) {
      window.location.href = '/index.html';
    }
  }
}
```

**Por que fazer isso?**
Sem essa chamada, o refresh token continua valido no Keycloak mesmo apos o logout. Alguem com acesso ao token poderia usa-lo para gerar novos access tokens.

---

### 4.4 ESQUECI MINHA SENHA

| Item | Valor |
|------|-------|
| **Endpoint** | `POST /api/v1/auth/forgot-password` |
| **Requer token?** | NAO (publico) |
| **Arquivo backend** | `AuthController.java` |
| **Arquivo frontend** | `ForgotPasswordController.js` (precisa atualizar) |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "email": "carlos@safralogic.com"
}
```

**O que retorna:** 200 OK (sem corpo)
- O backend envia um email com um codigo de 6 digitos
- Retorna 200 mesmo se o email nao existir (seguranca: evita que descubram quais emails estao cadastrados)

**Como integrar:**

1. Abra `src/controllers/ForgotPasswordController.js`
2. Encontre onde o formulario e enviado e substitua a logica mock:

```javascript
// Chamada ao backend
async handleForgotPassword(email) {
  try {
    await ApiService.post('/auth/forgot-password', { email }, { skipAuth: true });

    // Sempre mostra sucesso (mesmo se email nao existir - seguranca)
    NotificationSystem.alert(
      'Email Enviado',
      'Se este email estiver cadastrado, voce recebera um codigo de recuperacao.',
      'success'
    );

    // Redireciona para tela de resetar senha
    // (voce precisa criar essa tela - veja secao 4.5)

  } catch (erro) {
    NotificationSystem.alert('Erro', 'Tente novamente mais tarde.', 'error');
  }
}
```

---

### 4.5 RESETAR SENHA

| Item | Valor |
|------|-------|
| **Endpoint** | `POST /api/v1/auth/reset-password` |
| **Requer token?** | NAO (publico) |
| **Arquivo backend** | `AuthController.java` |
| **Arquivo frontend** | Precisa criar tela ou adicionar em `ForgotPasswordController.js` |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "email": "carlos@safralogic.com",
  "code": "123456",
  "newPassword": "NovaSenha123$"
}
```

**O que retorna:** 200 OK (sem corpo)

**Validacao da senha no backend:**
- Minimo 6 caracteres

**Como integrar:**

Voce precisa de um formulario com 3 campos: email, codigo e nova senha.

```javascript
async handleResetPassword(email, code, newPassword) {
  try {
    await ApiService.post('/auth/reset-password', {
      email,
      code,         // Codigo de 6 digitos que o usuario recebeu por email
      newPassword
    }, { skipAuth: true });

    NotificationSystem.alert(
      'Senha Alterada',
      'Sua senha foi alterada com sucesso! Faca login com a nova senha.',
      'success'
    );

    // Redireciona para login
    window.location.href = '/index.html';

  } catch (erro) {
    if (erro.status === 400) {
      NotificationSystem.alert('Erro', 'Codigo invalido ou expirado.', 'error');
    } else {
      NotificationSystem.alert('Erro', 'Tente novamente mais tarde.', 'error');
    }
  }
}
```

---

### 4.6 CRIAR USUARIO

| Item | Valor |
|------|-------|
| **Endpoint** | `POST /api/v1/users` |
| **Requer token?** | NAO (endpoint publico, mas logica exige role ADMIN via @PreAuthorize) |
| **Arquivo backend** | `UserController.java` |
| **Arquivo frontend** | Tela de administracao (precisa integrar) |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "firstName": "Maria",
  "lastName": "Silva",
  "email": "maria@safralogic.com"
}
```

**Validacoes:**
- `firstName`: obrigatorio, 2-50 caracteres
- `lastName`: obrigatorio, 2-50 caracteres
- `email`: obrigatorio, formato valido de email

**O que retorna (sucesso - 201):**
```json
{
  "id": "a1b2c3d4-e5f6-7890-abcd-ef1234567890",
  "username": "maria.silva",
  "firstName": "Maria",
  "lastName": "Silva",
  "email": "maria@safralogic.com"
}
```

**O que acontece por tras:**
1. Backend cria usuario no Keycloak
2. Keycloak gera um username automatico (firstName.lastName)
3. Keycloak gera uma senha temporaria
4. Backend envia email para o usuario com a senha temporaria
5. Usuario usa essa senha para fazer login pela primeira vez
6. Sistema pede para trocar a senha (isPasswordChangeRequired = true)

**Como integrar:**

Crie um service ou use direto no controller da tela de administracao:

```javascript
// src/services/UserService.js (criar este arquivo)
import { ApiService } from './ApiService.js';

export class UserService {

  /**
   * Cria um novo usuario
   * Requer role ADMIN
   */
  static async createUser(firstName, lastName, email) {
    return ApiService.post('/users', { firstName, lastName, email });
  }
}
```

No controller da tela de administracao:

```javascript
import { UserService } from '../services/UserService.js';
import { NotificationSystem } from '../services/NotificationSystem.js';

async handleCreateUser() {
  const firstName = document.getElementById('firstName').value;
  const lastName = document.getElementById('lastName').value;
  const email = document.getElementById('email').value;

  try {
    const novoUsuario = await UserService.createUser(firstName, lastName, email);

    NotificationSystem.alert(
      'Usuario Criado',
      `Usuario ${novoUsuario.username} criado! Um email com a senha temporaria foi enviado para ${email}.`,
      'success'
    );

    // Atualiza a lista de usuarios na tela
    this.loadUsers();

  } catch (erro) {
    if (erro.status === 409) {
      NotificationSystem.alert('Erro', 'Este email ja esta cadastrado.', 'error');
    } else if (erro.status === 400) {
      NotificationSystem.alert('Erro', 'Verifique os dados informados.', 'error');
    } else {
      NotificationSystem.alert('Erro', 'Erro ao criar usuario. Tente novamente.', 'error');
    }
  }
}
```

---

### 4.7 DELETAR USUARIO

| Item | Valor |
|------|-------|
| **Endpoint** | `DELETE /api/v1/users/{id}` |
| **Requer token?** | SIM |
| **Role necessaria** | ADMIN |
| **Arquivo backend** | `UserController.java` |
| **Status** | PENDENTE |

**O que enviar:** Nada no corpo. O ID vai na URL.

**O que retorna:** 204 No Content (sem corpo)

**Como integrar:**

```javascript
// Adicionar no UserService.js:
static async deleteUser(userId) {
  return ApiService.delete(`/users/${userId}`);
}
```

No controller:

```javascript
async handleDeleteUser(userId, userName) {
  // Confirmacao antes de deletar (IMPORTANTE!)
  const result = await Swal.fire({
    title: 'Tem certeza?',
    text: `Voce esta prestes a excluir o usuario ${userName}. Esta acao nao pode ser desfeita!`,
    icon: 'warning',
    showCancelButton: true,
    confirmButtonColor: '#d33',
    cancelButtonColor: '#3085d6',
    confirmButtonText: 'Sim, excluir!',
    cancelButtonText: 'Cancelar'
  });

  if (!result.isConfirmed) return;

  try {
    await UserService.deleteUser(userId);

    NotificationSystem.alert('Excluido', 'Usuario removido com sucesso.', 'success');
    this.loadUsers(); // Atualiza a lista

  } catch (erro) {
    if (erro.status === 404) {
      NotificationSystem.alert('Erro', 'Usuario nao encontrado.', 'error');
    } else if (erro.status === 403) {
      NotificationSystem.alert('Erro', 'Voce nao tem permissao para excluir usuarios.', 'error');
    } else {
      NotificationSystem.alert('Erro', 'Erro ao excluir usuario.', 'error');
    }
  }
}
```

---

### 4.8 ATUALIZAR EMAIL

| Item | Valor |
|------|-------|
| **Endpoint** | `PUT /api/v1/users/{id}/email` |
| **Requer token?** | SIM |
| **Arquivo backend** | `UserController.java` |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "email": "novo.email@safralogic.com"
}
```

**O que retorna (sucesso - 200):**
```json
{
  "id": "a1b2c3d4-...",
  "username": "carlos.neto",
  "firstName": "Carlos",
  "lastName": "Neto",
  "email": "novo.email@safralogic.com"
}
```

**Como integrar:**

```javascript
// Adicionar no UserService.js:
static async updateEmail(userId, newEmail) {
  return ApiService.put(`/users/${userId}/email`, { email: newEmail });
}
```

No controller do perfil:

```javascript
async handleUpdateEmail() {
  const newEmail = document.getElementById('email').value;
  const userId = authStore.user.id; // Pega o ID do usuario logado

  try {
    const updatedUser = await UserService.updateEmail(userId, newEmail);

    // Atualiza o AuthStore com o novo email
    authStore.updateUser({ email: updatedUser.email });

    NotificationSystem.alert('Sucesso', 'Email atualizado!', 'success');

  } catch (erro) {
    NotificationSystem.alert('Erro', 'Erro ao atualizar email.', 'error');
  }
}
```

---

### 4.9 DEFINIR SENHA PERMANENTE

| Item | Valor |
|------|-------|
| **Endpoint** | `PUT /api/v1/users/{id}/password` |
| **Requer token?** | NAO (publico - usuario define na primeira vez) |
| **Arquivo backend** | `UserController.java` |
| **Status** | PENDENTE |

**Quando usar:** Quando um usuario novo recebe a senha temporaria e precisa definir uma senha permanente.

**O que enviar:**
```json
{
  "newPassword": "MinhaSenhaForte123$"
}
```

**Validacao da senha (regex do backend):**
- Minimo 8 caracteres
- Pelo menos 1 letra maiuscula
- Pelo menos 1 letra minuscula
- Pelo menos 1 numero
- Pelo menos 1 caractere especial (@$!%*?&)

**O que retorna:** 204 No Content (sem corpo)

**Como integrar:**

```javascript
// Adicionar no UserService.js:
static async setPassword(userId, newPassword) {
  return ApiService.put(`/users/${userId}/password`, { newPassword }, { skipAuth: true });
}
```

Voce vai precisar de uma tela de "Definir Nova Senha" para quando o login retornar `isPasswordChangeRequired: true`. Exemplo:

```javascript
async handleSetPassword() {
  const newPassword = document.getElementById('newPassword').value;
  const confirmPassword = document.getElementById('confirmPassword').value;

  // Validacao local
  if (newPassword !== confirmPassword) {
    NotificationSystem.alert('Erro', 'As senhas nao coincidem.', 'error');
    return;
  }

  // Validacao de complexidade
  const passwordRegex = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[@$!%*?&])[A-Za-z\d@$!%*?&]{8,}$/;
  if (!passwordRegex.test(newPassword)) {
    NotificationSystem.alert('Erro',
      'A senha deve ter no minimo 8 caracteres, incluindo maiuscula, minuscula, numero e caractere especial.',
      'error'
    );
    return;
  }

  try {
    // userId vem do contexto (ex: passado via query param ou armazenado temporariamente)
    await UserService.setPassword(userId, newPassword);

    NotificationSystem.alert('Sucesso', 'Senha definida! Faca login com sua nova senha.', 'success');
    window.location.href = '/index.html';

  } catch (erro) {
    if (erro.status === 400) {
      NotificationSystem.alert('Erro', 'Senha nao atende aos requisitos de seguranca.', 'error');
    } else {
      NotificationSystem.alert('Erro', 'Erro ao definir senha.', 'error');
    }
  }
}
```

---

### 4.10 ATRIBUIR ROLE

| Item | Valor |
|------|-------|
| **Endpoint** | `PUT /api/v1/users/{id}/role` |
| **Requer token?** | SIM |
| **Role necessaria** | ADMIN |
| **Arquivo backend** | `UserController.java` |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "role": "ADMIN"
}
```

**Roles disponiveis:**
- `ADMIN` - Acesso total ao sistema
- `SUPERVISOR` - Acesso limitado

**O que retorna:** 204 No Content (sem corpo)

**Como integrar:**

```javascript
// Adicionar no UserService.js:
static async assignRole(userId, role) {
  return ApiService.put(`/users/${userId}/role`, { role });
}
```

No controller:

```javascript
async handleAssignRole(userId, role) {
  try {
    await UserService.assignRole(userId, role);
    NotificationSystem.alert('Sucesso', `Role ${role} atribuida!`, 'success');
    this.loadUsers();
  } catch (erro) {
    if (erro.status === 403) {
      NotificationSystem.alert('Erro', 'Voce nao tem permissao.', 'error');
    } else if (erro.status === 400) {
      NotificationSystem.alert('Erro', 'Role invalida. Use ADMIN ou SUPERVISOR.', 'error');
    } else {
      NotificationSystem.alert('Erro', 'Erro ao atribuir role.', 'error');
    }
  }
}
```

---

### 4.11 REMOVER ROLE

| Item | Valor |
|------|-------|
| **Endpoint** | `DELETE /api/v1/users/{id}/role` |
| **Requer token?** | SIM |
| **Role necessaria** | ADMIN |
| **Arquivo backend** | `UserController.java` |
| **Status** | PENDENTE |

**O que enviar:**
```json
{
  "role": "SUPERVISOR"
}
```

**O que retorna:** 204 No Content (sem corpo)

**Como integrar:**

```javascript
// Adicionar no UserService.js:
static async removeRole(userId, role) {
  // DELETE com body: precisa usar request() diretamente
  // pois ApiService.delete() nao envia body por padrao
  return ApiService.request('DELETE', `/users/${userId}/role`, { role });
}
```

> **Nota:** O metodo `ApiService.delete()` nao envia body. Para endpoints DELETE que precisam de body (como este), use `ApiService.request()` diretamente.

---

## 5. Regras importantes

### 5.1 Endpoints publicos vs protegidos

| Tipo | Precisa de token? | Exemplos |
|------|-------------------|----------|
| **Publico** | NAO | login, refresh-token, forgot-password, reset-password, set-password |
| **Protegido** | SIM | logout, criar usuario, deletar usuario, atribuir role |
| **Protegido + ADMIN** | SIM + role ADMIN | criar usuario, deletar usuario, atribuir/remover role |

### 5.2 Como o token e enviado

O `ApiService` ja envia o token automaticamente. Voce so precisa usar `{ skipAuth: true }` nos endpoints publicos quando nao houver token armazenado (login, reset password, etc).

### 5.3 O que acontece quando o token expira

1. O `TokenService` verifica a cada 60 segundos
2. Se expirou, tenta renovar usando o refresh token (`POST /auth/refresh-token`)
3. Se o refresh token tambem expirou, faz logout automatico
4. Se qualquer requisicao retorna 401, o `ApiService` limpa os tokens e redireciona para o login

### 5.4 Como saber a role do usuario logado

```javascript
import { authStore } from '../stores/AuthStore.js';

// Verificar role
if (authStore.hasRole('admin')) {
  // Mostra botoes de admin
}

// Verificar permissao
if (authStore.hasPermission('users:create')) {
  // Mostra botao de criar usuario
}

// Pegar dados do usuario
const user = authStore.getUser();
console.log(user.username); // "carlos.neto"
console.log(user.email);    // "carlos@safralogic.com"
console.log(user.role);     // "admin"
```

### 5.5 Formato de erro do backend

Quando o backend retorna erro de validacao, o corpo segue este formato:

```json
{
  "timestamp": "2025-02-07T10:30:00",
  "status": 400,
  "error": "Bad Request",
  "messages": [
    "firstName: tamanho deve ser entre 2 e 50",
    "email: deve ser um email valido"
  ],
  "path": "/api/v1/users"
}
```

Voce pode usar `erro.data.messages` no catch para mostrar mensagens especificas.

---

## 6. Checklist de integracao

Marque conforme for completando:

### Autenticacao
- [x] Login (`POST /auth/login`)
- [x] Refresh Token (`POST /auth/refresh-token`)
- [ ] Logout (`POST /auth/logout`) - Adicionar chamada ao backend antes de limpar localmente
- [ ] Esqueci Senha (`POST /auth/forgot-password`) - Conectar formulario ao backend
- [ ] Resetar Senha (`POST /auth/reset-password`) - Criar tela com 3 campos (email, codigo, nova senha)

### Gerenciamento de Usuarios
- [ ] Criar Usuario (`POST /users`) - Integrar na tela de administracao
- [ ] Deletar Usuario (`DELETE /users/{id}`) - Adicionar botao com confirmacao
- [ ] Atualizar Email (`PUT /users/{id}/email`) - Integrar na tela de perfil
- [ ] Definir Senha Permanente (`PUT /users/{id}/password`) - Criar tela de primeiro acesso
- [ ] Atribuir Role (`PUT /users/{id}/role`) - Adicionar select na tela de administracao
- [ ] Remover Role (`DELETE /users/{id}/role`) - Adicionar botao na tela de administracao

### Servico centralizado
- [ ] Criar `src/services/UserService.js` com todos os metodos de usuario

### Telas a criar
- [ ] Tela de "Resetar Senha" (email + codigo + nova senha)
- [ ] Tela de "Definir Senha" (primeiro acesso apos receber senha temporaria)

---

## 7. Erros comuns e como resolver

### Erro: "Failed to fetch" ou "Network Error"
**Causa:** Backend nao esta rodando.
**Solucao:** Inicie o backend com `docker compose up` ou `./mvnw spring-boot:run`

### Erro: 401 Unauthorized em endpoints protegidos
**Causa:** Token expirou ou nao esta sendo enviado.
**Solucao:**
1. Verifique se o usuario esta logado: `authStore.isAuthenticated`
2. Verifique se o token existe: `TokenStorage.getAccessToken()`
3. Se expirou, o refresh deveria renovar automaticamente

### Erro: 403 Forbidden
**Causa:** Usuario nao tem a role necessaria (ex: tentou criar usuario sem ser ADMIN).
**Solucao:** Verifique a role do usuario: `authStore.hasRole('admin')`

### Erro: 409 Conflict (ao criar usuario)
**Causa:** Email ja esta cadastrado no Keycloak.
**Solucao:** Use outro email ou verifique se o usuario ja existe.

### Erro: 428 Precondition Required (ao fazer login)
**Causa:** Usuario precisa trocar a senha.
**Solucao:** Redirecione para a tela de "Definir Senha Permanente" (secao 4.9).

### Erro: CORS (Access-Control-Allow-Origin)
**Causa:** Frontend esta acessando o backend diretamente sem usar o proxy.
**Solucao:**
1. Nunca use `http://localhost:8082` no codigo do frontend
2. Sempre use caminhos relativos: `/api/v1/...`
3. Verifique se o Vite esta rodando (proxy so funciona no dev server)

### Erro: "Token expired" constante
**Causa:** Relogio do servidor e do Keycloak estao dessincronizados.
**Solucao:**
1. Verifique se o Keycloak esta rodando: `http://localhost:8081`
2. Verifique os logs do backend: `docker compose logs backend`

---

## Referencia rapida de arquivos

| O que | Onde |
|-------|------|
| Proxy (config) | `frontend/config/vite.config.js` |
| Variaveis de ambiente | `frontend/.env` |
| Servico de API | `frontend/src/services/ApiService.js` |
| Servico de Auth | `frontend/src/services/AuthService.js` |
| Servico de Token | `frontend/src/services/TokenService.js` |
| Store de Auth | `frontend/src/stores/AuthStore.js` |
| Adapter de Usuario | `frontend/src/adapters/UserAdapter.js` |
| JWT Utilities | `frontend/src/utils/jwt.js` |
| Config centralizada | `frontend/src/config/config.js` |
| Controller de Login | `frontend/src/controllers/LoginController.js` |
| Controller base | `frontend/src/core/BaseController.js` |
| Backend Auth | `backend/src/.../controller/AuthController.java` |
| Backend Users | `backend/src/.../controller/UserController.java` |
| Backend Security | `backend/src/.../config/security/SecurityConfig.java` |
| Backend Properties | `backend/src/main/resources/application.properties` |
