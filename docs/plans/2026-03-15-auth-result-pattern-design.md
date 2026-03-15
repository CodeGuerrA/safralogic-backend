# Design: Auth Result Pattern — Sealed Interface

**Data:** 2026-03-15
**Escopo:** Refatorar `AuthController.login()` para usar Result Pattern em vez de try-catch

## Problema

`AuthController.login()` contém um `try-catch` que captura `UserBusinessException(MANDATORY_PASSWORD_CHANGE)` — uma condição esperada de negócio — e executa lógica de orquestração (lookup de userId). Controllers devem ser "burros": apenas mapear entrada/saída HTTP.

## Solução Adotada: Sealed Interface no Facade (Abordagem 3)

### Novo tipo: `AuthLoginResult` (sealed interface)

```java
public sealed interface AuthLoginResult
    permits AuthLoginResult.Success, AuthLoginResult.PasswordChangeRequired {
    record Success(String accessToken, String refreshToken, Long expiresIn) implements AuthLoginResult {}
    record PasswordChangeRequired(String userId) implements AuthLoginResult {}
}
```

### Fluxo refatorado

```
AuthController.login()
  └─ authFacade.login() → AuthLoginResult
       ├─ Success → 200 OK
       └─ PasswordChangeRequired → 428 PRECONDITION_REQUIRED
```

`AuthFacadeImpl.login()` absorve a exceção de senha temporária, busca `userId` via `UserFindPort` (já injetado) e retorna o tipo correto.

### Arquivos alterados

| Arquivo | Mudança |
|---|---|
| `AuthLoginResult.java` | Novo |
| `AuthFacade.java` | Assinatura de `login()` |
| `AuthFacadeImpl.java` | Implementação de `login()` |
| `AuthController.java` | Remove try-catch, switch exhaustive |

### Não muda

`AuthTokenResult`, `AuthPort`, `KeycloakAuthAdapter`, `KeycloakAuthMapper`

## Vantagens

- Controller linear e sem lógica de negócio
- Switch exhaustive: compilador força tratamento se novos casos forem adicionados
- `AuthPort` (domínio) intocado
- Elimina overhead de stack trace no fluxo de senha temporária
