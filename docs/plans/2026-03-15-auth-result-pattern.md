# Auth Result Pattern — Sealed Interface Implementation Plan

> **For Claude:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Eliminar o try-catch do `AuthController.login()` usando uma sealed interface `AuthLoginResult` que torna o fluxo de senha temporária um resultado explícito de negócio.

**Architecture:** `AuthFacadeImpl.login()` absorve a `UserBusinessException(MANDATORY_PASSWORD_CHANGE)`, busca o `userId` via `UserFindPort` (já injetado) e retorna `AuthLoginResult.PasswordChangeRequired`. O controller usa um switch exhaustive — sem try-catch, sem lógica de negócio.

**Tech Stack:** Java 21 sealed interfaces, records, MapStruct, Mockito/JUnit 5, Maven

---

### Task 1: Criar `AuthLoginResult` sealed interface

**Files:**
- Create: `src/main/java/com/safralogic/backend/modules/user/domain/dto/AuthLoginResult.java`

**Step 1: Escrever o arquivo**

```java
package com.safralogic.backend.modules.user.domain.dto;

/**
 * Resultado do login. Sealed interface com dois estados possíveis:
 * sucesso com tokens, ou troca de senha obrigatória.
 * O switch exhaustive no controller garante tratamento de todos os casos.
 */
public sealed interface AuthLoginResult
        permits AuthLoginResult.Success, AuthLoginResult.PasswordChangeRequired {

    record Success(
            String accessToken,
            String refreshToken,
            Long expiresIn) implements AuthLoginResult {
    }

    record PasswordChangeRequired(String userId) implements AuthLoginResult {
    }
}
```

**Step 2: Compilar para verificar sintaxe**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw compile -q 2>&1 | tail -20
```

Expected: BUILD SUCCESS (ou erros apenas nos próximos arquivos a alterar)

---

### Task 2: Atualizar `AuthFacade` interface

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/user/application/facade/AuthFacade.java`

**Step 1: Alterar assinatura de `login()` e remover `findUserIdByUsername`**

Substituir:
```java
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
```
Por:
```java
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
```

Substituir o método `login`:
```java
// ANTES
AuthTokenResult login(String username, String password);

// DEPOIS
AuthLoginResult login(String username, String password);
```

Remover completamente o método `findUserIdByUsername` (só era usado pelo controller, agora internalizado no Facade).

**Step 2: Compilar**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw compile -q 2>&1 | tail -20
```

Expected: erros de compilação em `AuthFacadeImpl` e `AuthController` — isso é esperado, serão corrigidos nas próximas tasks.

---

### Task 3: Atualizar `AuthFacadeImpl`

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/user/application/facade/AuthFacadeImpl.java`

**Step 1: Atualizar imports**

Adicionar:
```java
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
```

**Step 2: Substituir a implementação de `login()`**

```java
// ANTES
@Override
public AuthTokenResult login(String username, String password) {
    log.info("Facade: Executando operação de login");
    return userAuthenticator.authenticate(username, password);
}

// DEPOIS
@Override
public AuthLoginResult login(String username, String password) {
    log.info("Facade: Executando operação de login");
    try {
        AuthTokenResult tokens = userAuthenticator.authenticate(username, password);
        return new AuthLoginResult.Success(tokens.accessToken(), tokens.refreshToken(), tokens.expiresIn());
    } catch (UserBusinessException ex) {
        if (ex.getUserErrorCode() == UserErrorCode.MANDATORY_PASSWORD_CHANGE) {
            log.info("Facade: Senha temporária detectada, buscando userId para username: {}", username);
            String userId = userFindPort.findIdByUsername(username);
            return new AuthLoginResult.PasswordChangeRequired(userId);
        }
        throw ex;
    }
}
```

**Step 3: Remover o método `findUserIdByUsername`** (não faz mais parte da interface)

Apagar o método inteiro:
```java
@Override
public String findUserIdByUsername(String username) {
    log.info("Facade: Buscando userId por username");
    return userFindPort.findIdByUsername(username);
}
```

**Step 4: Compilar**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw compile -q 2>&1 | tail -20
```

Expected: erro apenas em `AuthController` — esperado.

---

### Task 4: Atualizar `AuthController`

**Files:**
- Modify: `src/main/java/com/safralogic/backend/modules/user/api/controller/AuthController.java`

**Step 1: Atualizar imports**

Remover:
```java
import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
```

Adicionar:
```java
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
```

**Step 2: Substituir o método `login()`**

```java
// ANTES
public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request) {
    log.info("Recebida requisição de login");

    try {
        AuthTokenResult result = authFacade.login(request.username(), request.password());
        log.info("Login realizado com sucesso");
        return ResponseEntity.ok(
                        LoginResponse.success(
                                        result.accessToken(),
                                        result.refreshToken(),
                                        result.expiresIn()));
    } catch (UserBusinessException ex) {
        if (ex.getUserErrorCode() == UserErrorCode.MANDATORY_PASSWORD_CHANGE) {
            log.info("Senha temporária detectada para usuario: {}", request.username());
            String userId = authFacade.findUserIdByUsername(request.username());
            return ResponseEntity.status(HttpStatus.PRECONDITION_REQUIRED)
                            .body(LoginResponse.passwordChangeRequired(userId));
        }
        throw ex;
    }
}

// DEPOIS
public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request) {
    log.info("Recebida requisição de login");
    return switch (authFacade.login(request.username(), request.password())) {
        case AuthLoginResult.Success s -> {
            log.info("Login realizado com sucesso");
            yield ResponseEntity.ok(LoginResponse.success(s.accessToken(), s.refreshToken(), s.expiresIn()));
        }
        case AuthLoginResult.PasswordChangeRequired p -> {
            log.info("Senha temporária detectada");
            yield ResponseEntity.status(HttpStatus.PRECONDITION_REQUIRED)
                    .body(LoginResponse.passwordChangeRequired(p.userId()));
        }
    };
}
```

**Step 3: Compilar — deve estar limpo agora**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw compile -q 2>&1 | tail -20
```

Expected: BUILD SUCCESS

---

### Task 5: Atualizar `AuthControllerTest`

> **Nota:** o teste existente tem um bug pré-existente: `should_ReturnPasswordChangeRequired_when_TemporaryPasswordDetected` assertava status 200 quando deveria ser 428. Corrigir junto.

**Files:**
- Modify: `src/test/java/com/safralogic/backend/modules/user/api/controller/AuthControllerTest.java`

**Step 1: Reescrever o arquivo de teste completo**

```java
package com.safralogic.backend.modules.user.api.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import com.safralogic.backend.modules.user.api.dto.request.LoginRequest;
import com.safralogic.backend.modules.user.api.dto.response.LoginResponse;
import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.facade.AuthFacade;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthFacade authFacade;

    @InjectMocks
    private AuthController authController;

    @Test
    void should_ReturnTokens_when_LoginSucceeds() {
        // Arrange
        LoginRequest request = new LoginRequest("user", "pass");
        when(authFacade.login("user", "pass"))
                .thenReturn(new AuthLoginResult.Success("access-token", "refresh-token", 3600L));

        // Act
        ResponseEntity<LoginResponse> response = authController.login(request);

        // Assert
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().isPasswordChangeRequired()).isFalse();
        assertThat(response.getBody().accessToken()).isEqualTo("access-token");
        assertThat(response.getBody().userId()).isNull();
    }

    @Test
    void should_Return428_when_TemporaryPasswordDetected() {
        // Arrange
        LoginRequest request = new LoginRequest("user", "temp-pass");
        when(authFacade.login("user", "temp-pass"))
                .thenReturn(new AuthLoginResult.PasswordChangeRequired("keycloak-uuid-123"));

        // Act
        ResponseEntity<LoginResponse> response = authController.login(request);

        // Assert
        assertThat(response.getStatusCode().value()).isEqualTo(428);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().isPasswordChangeRequired()).isTrue();
        assertThat(response.getBody().userId()).isEqualTo("keycloak-uuid-123");
        assertThat(response.getBody().accessToken()).isNull();
    }

    @Test
    void should_RethrowException_when_AuthenticationFails() {
        // Arrange
        LoginRequest request = new LoginRequest("user", "wrong-pass");
        UserBusinessException authException = new UserBusinessException(
                UserErrorCode.AUTHENTICATION_FAILED,
                "Credenciais inválidas",
                "user");
        when(authFacade.login("user", "wrong-pass")).thenThrow(authException);

        // Act & Assert
        assertThatThrownBy(() -> authController.login(request))
                .isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> assertThat(((UserBusinessException) ex).getUserErrorCode())
                        .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
    }
}
```

**Step 2: Rodar os testes do controller**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw test -pl . -Dtest=AuthControllerTest -q 2>&1 | tail -30
```

Expected: 3 tests PASSED

---

### Task 6: Criar `AuthFacadeImplTest`

**Files:**
- Create: `src/test/java/com/safralogic/backend/modules/user/application/facade/AuthFacadeImplTest.java`

**Step 1: Criar o teste**

```java
package com.safralogic.backend.modules.user.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.auth.UserLogout;
import com.safralogic.backend.modules.user.application.service.auth.UserTokenRefresher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryGenerationService;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryValidationService;
import com.safralogic.backend.modules.user.application.service.user.UserPermanentPasswordService;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

@ExtendWith(MockitoExtension.class)
class AuthFacadeImplTest {

    @Mock private UserAuthenticator userAuthenticator;
    @Mock private UserTokenRefresher userTokenRefresher;
    @Mock private PasswordRecoveryGenerationService passwordRecoveryGenerationService;
    @Mock private PasswordRecoveryValidationService passwordRecoveryValidationService;
    @Mock private UserFindPort userFindPort;
    @Mock private UserPermanentPasswordService userPermanentPasswordService;
    @Mock private NotificationPort notificationPort;
    @Mock private UserLogout userLogout;

    @InjectMocks
    private AuthFacadeImpl authFacade;

    @Test
    void should_ReturnSuccess_when_AuthenticateSucceeds() {
        // Arrange
        AuthTokenResult tokens = new AuthTokenResult("access", "refresh", 3600L);
        when(userAuthenticator.authenticate("user", "pass")).thenReturn(tokens);

        // Act
        AuthLoginResult result = authFacade.login("user", "pass");

        // Assert
        assertThat(result).isInstanceOf(AuthLoginResult.Success.class);
        AuthLoginResult.Success success = (AuthLoginResult.Success) result;
        assertThat(success.accessToken()).isEqualTo("access");
        assertThat(success.refreshToken()).isEqualTo("refresh");
        assertThat(success.expiresIn()).isEqualTo(3600L);
    }

    @Test
    void should_ReturnPasswordChangeRequired_when_MandatoryPasswordChangeThrown() {
        // Arrange
        when(userAuthenticator.authenticate("user", "temp"))
                .thenThrow(new UserBusinessException(
                        UserErrorCode.MANDATORY_PASSWORD_CHANGE,
                        "Senha temporária",
                        "user"));
        when(userFindPort.findIdByUsername("user")).thenReturn("keycloak-uuid-123");

        // Act
        AuthLoginResult result = authFacade.login("user", "temp");

        // Assert
        assertThat(result).isInstanceOf(AuthLoginResult.PasswordChangeRequired.class);
        AuthLoginResult.PasswordChangeRequired req = (AuthLoginResult.PasswordChangeRequired) result;
        assertThat(req.userId()).isEqualTo("keycloak-uuid-123");
    }

    @Test
    void should_RethrowException_when_AuthenticationFails() {
        // Arrange
        UserBusinessException authException = new UserBusinessException(
                UserErrorCode.AUTHENTICATION_FAILED, "Credenciais inválidas", "user");
        when(userAuthenticator.authenticate("user", "wrong")).thenThrow(authException);

        // Act & Assert
        assertThatThrownBy(() -> authFacade.login("user", "wrong"))
                .isInstanceOf(UserBusinessException.class)
                .satisfies(ex -> assertThat(((UserBusinessException) ex).getUserErrorCode())
                        .isEqualTo(UserErrorCode.AUTHENTICATION_FAILED));
    }
}
```

**Step 2: Rodar o teste do facade**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw test -pl . -Dtest=AuthFacadeImplTest -q 2>&1 | tail -30
```

Expected: 3 tests PASSED

---

### Task 7: Rodar todos os testes e commitar

**Step 1: Rodar a suite completa**

```bash
cd /home/carlos-garcia/safra-logic-backend && ./mvnw test -q 2>&1 | tail -30
```

Expected: BUILD SUCCESS, zero falhas

**Step 2: Commitar**

```bash
cd /home/carlos-garcia/safra-logic-backend && git add \
  src/main/java/com/safralogic/backend/modules/user/domain/dto/AuthLoginResult.java \
  src/main/java/com/safralogic/backend/modules/user/application/facade/AuthFacade.java \
  src/main/java/com/safralogic/backend/modules/user/application/facade/AuthFacadeImpl.java \
  src/main/java/com/safralogic/backend/modules/user/api/controller/AuthController.java \
  src/test/java/com/safralogic/backend/modules/user/api/controller/AuthControllerTest.java \
  src/test/java/com/safralogic/backend/modules/user/application/facade/AuthFacadeImplTest.java \
  docs/plans/

git commit -m "$(cat <<'EOF'
refactor(auth): aplicar Result Pattern com sealed interface no login

Remove try-catch do AuthController movendo a lógica de senha temporária
para o AuthFacadeImpl. Controller usa switch exhaustive sobre AuthLoginResult.

- Adiciona AuthLoginResult sealed interface (Success | PasswordChangeRequired)
- AuthFacadeImpl absorve MANDATORY_PASSWORD_CHANGE e retorna tipo correto
- AuthController fica linear: sem try-catch, sem lógica de negócio
- Remove findUserIdByUsername da interface AuthFacade (internalizou no Facade)
- Corrige bug pré-existente no AuthControllerTest (status 428, não 200)
- Adiciona AuthFacadeImplTest cobrindo os 3 cenários do login

Co-Authored-By: Claude Sonnet 4.6 <noreply@anthropic.com>
EOF
)"
```
