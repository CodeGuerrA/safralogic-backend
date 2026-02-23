# Plano de Implementação - Fluxo Seguro de Senha Permanente

## Descrição do Objetivo
Aumentar a segurança do fluxo "Definir Senha Permanente" ao:
1. Retornar o `userId` na `LoginResponse` quando o status for `428 Precondition Required`. Isso permite que o frontend saiba qual ID de usuário usar para o endpoint de atualização de senha.
2. Exigir a `oldPassword` (senha temporária) no `UserSetPasswordRequest` para verificar a identidade do usuário antes de alterar a senha.
3. Validar a `oldPassword` no Provedor de Identidade (Keycloak) antes de permitir a atualização da senha.

## Revisão do Usuário Necessária
> [!IMPORTANT]
> Esta alteração introduz uma mudança de quebra (breaking change) no esquema `UserSetPasswordRequest` (adicionando o campo `oldPassword`). O frontend deve ser atualizado para enviar este campo.

## Mudanças Propostas

### Módulo: User

#### [MODIFICAR] [AuthResult.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/domain/port/AuthResult.java)
- *Decisão de Design*: Manter `AuthResult` como está. O `AuthResult` retornado pelo `AuthPort` serve ao controlador. Se adicionarmos `userId` ao `AuthResult`, teremos que alterar o `AuthPort`, o que não é ideal pois o `AuthPort` (infraestrutura de auth) não conhece necessariamente o `userId` local.
- O `AuthController` irá buscar manualmente o ID do Usuário usando o username da requisição para popular a `LoginResponse`.

#### [MODIFICAR] [LoginResponse.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/api/dto/response/LoginResponse.java)
- Adicionar o campo `userId`.
- Atualizar as fábricas estáticas (static factories) para aceitar o `userId`.

#### [MODIFICAR] [AuthController.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/api/controller/AuthController.java)
- Injetar `UserModuleFacade` (será necessário adicionar método de busca na Facade).
- No método `login`:
  - Se `result.isPasswordChangeRequired()` chamar `userModuleFacade.findUserByEmail(request.username())` para obter o ID.
  - Retornar `LoginResponse` preenchido com o ID.

#### [MODIFICAR] [UserSetPasswordRequest.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/api/dto/request/UserSetPasswordRequest.java)
- Adicionar campo `String oldPassword`.
- Adicionar validação `@NotBlank`.

#### [MODIFICAR] [UserModuleFacade.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/application/facade/UserModuleFacade.java)
- Atualizar a assinatura de `setPermanentPassword` para aceitar `oldPassword`.
- Adicionar método `User findUserByEmail(String email)` (para ser usado pelo `AuthController`).

#### [MODIFICAR] [UserModuleFacadeImpl.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/application/facade/UserModuleFacadeImpl.java)
- Implementar `findUserByEmail` delegando para `UserFinderService` ou `UserFindPort`.
- Atualizar `setPermanentPassword` para passar `oldPassword` para o serviço.

#### [MODIFICAR] [UserPermanentPasswordSetter.java](file:///home/carlos-garcia/Documentos/safralogic-backend/src/main/java/com/safralogic/best_whip_connect_backend/modules/user/application/service/UserPermanentPasswordSetter.java)
- Atualizar `setPermanentPasswordByLocalId` para aceitar `oldPassword`.
- Dentro do método:
  1. Recuperar Usuário pelo ID.
  2. Chamar `authPort.authenticate(user.getUsername(), oldPassword)` para validar as credenciais antigas.
     - Esperar `AuthResult.passwordChangeRequired` ou `success`. Se ocorrer exceção, significa senha inválida.
  3. Se válido, prosseguir para `identityProviderPort.setPermanentPassword`.

## Plano de Verificação

### Verificação Manual
1. **Fluxo de Login**:
   - Criar um novo usuário (via POST /users).
   - Tentar login com a senha temporária.
   - Verificar se a resposta 428 contém o `userId`.
2. **Fluxo de Atualização de Senha**:
   - Chamar PUT /users/{id}/password com a `oldPassword` válida.
   - Verificar 204 Sucesso.
   - Tentar login com a nova senha -> Deve funcionar.
3. **Teste de Segurança**:
   - Chamar PUT /users/{id}/password com `oldPassword` INVÁLIDA.
   - Verificar erro (401 ou 400).
