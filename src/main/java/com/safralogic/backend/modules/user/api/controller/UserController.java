package com.safralogic.backend.modules.user.api.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.user.api.dto.request.*;
import com.safralogic.backend.modules.user.api.dto.response.EmailChangeConfirmationResponse;
import com.safralogic.backend.modules.user.api.dto.response.PendingEmailChangeResponse;
import com.safralogic.backend.modules.user.api.dto.response.UserResponse;
import com.safralogic.backend.modules.user.api.mapper.UserMapper;
import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.facade.EmailChangeFacade;
import com.safralogic.backend.modules.user.application.facade.UserModuleFacade;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeConfirmationResult;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.shared.exception.dto.AdvancedErrorResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

// Controller responsável pelos endpoints de gerenciamento de usuários
@Slf4j
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Endpoints para gerenciamento de usuários")
public class UserController {

        private final UserModuleFacade userModuleFacade;
        private final EmailChangeFacade emailChangeFacade;
        private final UserMapper userMapper;

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        @PreAuthorize("hasRole('DEV')")
        @Operation(summary = "Criar usuário", description = "Cria um novo usuário no sistema e no Keycloak. O usuário receberá um email de boas-vindas com senha temporária. Requer role DEV.")
        @ApiResponses({
                        @ApiResponse(responseCode = "201", description = "Usuário criado com sucesso", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "Email já cadastrado no sistema", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<UserResponse> createUser(
                        @RequestBody @Valid CreateUserRequest request) {

                log.info("Recebida requisicao de criacao de usuario");

                CreateUserDomainRequest domainRequest = new CreateUserDomainRequest(
                                request.email(), request.firstName(), request.lastName());

                User savedUser = userModuleFacade.createUser(domainRequest);
                UserResponse createdUserResponse = userMapper.toResponse(savedUser);

                log.info("Usuario criado com sucesso: id={}", savedUser.getKeycloakId());
                return ResponseEntity
                                .status(HttpStatus.CREATED)
                                .body(createdUserResponse);
        }

        @DeleteMapping("/{id}")
        @PreAuthorize("hasRole('DEV')")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar usuário", description = "Desativa o usuário (exclusão lógica): o registro é mantido no banco e o acesso é bloqueado no sistema e no Keycloak. Para restaurar, use PATCH /users/{id}/reactivate. Requer role DEV.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Usuário desativado com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> deleteUser(
                        @Parameter(description = "ID do usuário", example = "1", required = true) @PathVariable String id) {

                log.info("Recebida requisicao de delecao de usuario: id={}", id);

                userModuleFacade.deleteUser(id);

                log.info("Usuario deletado com sucesso: id={}", id);
                return ResponseEntity.noContent().build();
        }

        @PatchMapping("/{id}/reactivate")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @PreAuthorize("hasRole('DEV')")
        @Operation(summary = "Reativar usuário", description = "Reativa um usuário que sofreu soft delete, restaurando seu acesso no sistema e no Keycloak. Requer role DEV.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Usuário reativado com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> reactivateUser(
                        @Parameter(description = "ID do usuário", example = "1", required = true) @PathVariable String id) {

                log.info("Recebida requisicao de reativacao de usuario: id={}", id);

                userModuleFacade.reactivateUser(id);

                log.info("Usuario reativado com sucesso: id={}", id);
                return ResponseEntity.noContent().build();
        }

        @PutMapping("/{id}/email")
        @PreAuthorize("@userAccess.isSelf(#id, authentication)")
        @Operation(summary = "Troca direta de e-mail (aposentada)", description = "Rota antiga, que trocava o e-mail sem senha. Responde 410 Gone com o código EMAIL_CHANGE_FLOW_CHANGED; a troca agora é POST /users/{id}/email-change, com a senha atual e a confirmação nos dois e-mails.", deprecated = true)
        @ApiResponse(responseCode = "410", description = "Fluxo aposentado (code EMAIL_CHANGE_FLOW_CHANGED)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        public ResponseEntity<Void> updateEmailRetired(
                        @Parameter(description = "ID do usuário", required = true) @PathVariable String id) {

                // Não chama serviço nenhum: o app móvel antigo só precisa saber que o fluxo mudou.
                throw new UserBusinessException(UserErrorCode.EMAIL_CHANGE_FLOW_CHANGED,
                                "Rota antiga de troca direta de e-mail chamada", id);
        }

        @PostMapping("/{id}/email-change")
        @PreAuthorize("@userAccess.isSelf(#id, authentication)")
        @ResponseStatus(HttpStatus.ACCEPTED)
        @Operation(summary = "Pedir troca de e-mail", description = "Exige a senha atual. Não troca o e-mail: guarda o endereço novo como pendente, envia o link de confirmação ao endereço novo e outro (com o \"não fui eu\") ao atual. O e-mail antigo continua valendo até os DOIS confirmarem. Só o próprio usuário (nem DEV troca, pois não tem a senha).")
        @ApiResponses({
                        @ApiResponse(responseCode = "202", description = "Pedido aceito; faltam as confirmações nos dois e-mails", content = @Content(schema = @Schema(implementation = PendingEmailChangeResponse.class))),
                        @ApiResponse(responseCode = "400", description = "E-mail inválido, igual ao atual, ou senha atual incorreta (code EMAIL_CHANGE_WRONG_PASSWORD)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "E-mail já usado por outra conta", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "429", description = "Muitas tentativas", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<PendingEmailChangeResponse> requestEmailChange(
                        @Parameter(description = "ID do usuário", required = true) @PathVariable String id,
                        @RequestBody @Valid RequestEmailChangeRequest request) {

                log.info("Recebido pedido de troca de email: userId={}", id);

                PendingEmailChange pending = emailChangeFacade.requestChange(id, request.newEmail(),
                                request.currentPassword());

                return ResponseEntity.status(HttpStatus.ACCEPTED)
                                .body(PendingEmailChangeResponse.from(pending));
        }

        @GetMapping("/{id}/email-change")
        @PreAuthorize("@userAccess.isSelf(#id, authentication)")
        @Operation(summary = "Troca de e-mail pendente", description = "Devolve a troca aguardando confirmação, ou 204 se não houver.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Há troca pendente", content = @Content(schema = @Schema(implementation = PendingEmailChangeResponse.class))),
                        @ApiResponse(responseCode = "204", description = "Nenhuma troca pendente")
        })
        public ResponseEntity<PendingEmailChangeResponse> pendingEmailChange(
                        @Parameter(description = "ID do usuário", required = true) @PathVariable String id) {

                return emailChangeFacade.findPending(id)
                                .map(pending -> ResponseEntity
                                                .ok(PendingEmailChangeResponse.from(pending)))
                                .orElseGet(() -> ResponseEntity.noContent().build());
        }

        @DeleteMapping("/{id}/email-change")
        @PreAuthorize("@userAccess.isSelf(#id, authentication)")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Cancelar troca de e-mail pendente", description = "Descarta a troca pendente e invalida os links enviados.")
        @ApiResponse(responseCode = "204", description = "Troca cancelada (ou não havia nenhuma)")
        public ResponseEntity<Void> cancelEmailChange(
                        @Parameter(description = "ID do usuário", required = true) @PathVariable String id) {

                emailChangeFacade.cancelOwnChange(id);
                return ResponseEntity.noContent().build();
        }

        @PostMapping("/email-change/confirm")
        @Operation(summary = "Confirmar a troca de e-mail", description = "Público: a prova é o token do link enviado ao endereço novo ou ao atual (uso único, 1 hora). O primeiro link só marca aquele endereço (WAITING_OTHER_ADDRESS); o segundo, em qualquer ordem, troca o e-mail no Keycloak e no banco e encerra as sessões da conta (COMPLETED).")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Link aceito", content = @Content(schema = @Schema(implementation = EmailChangeConfirmationResponse.class))),
                        @ApiResponse(responseCode = "400", description = "Link inválido, vencido ou já usado (code EMAIL_CHANGE_TOKEN_INVALID)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "409", description = "O endereço passou a ser de outra conta", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<EmailChangeConfirmationResponse> confirmEmailChange(
                        @RequestBody @Valid EmailChangeTokenRequest request) {
                EmailChangeConfirmationResult result = emailChangeFacade.confirmChange(request.token());
                return ResponseEntity.ok(new EmailChangeConfirmationResponse(
                                result.completed() ? "COMPLETED" : "WAITING_OTHER_ADDRESS", result.sessionsEnded()));
        }

        @PostMapping("/email-change/cancel")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Cancelar troca de e-mail pelo \"não fui eu\"", description = "Público: a prova é o token do link \"não fui eu\" enviado ao endereço atual (uso único, 1 hora). Vale até a troca ser concluída.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Troca cancelada"),
                        @ApiResponse(responseCode = "400", description = "Link inválido, vencido ou já usado (code EMAIL_CHANGE_TOKEN_INVALID)", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> cancelEmailChangeByToken(@RequestBody @Valid EmailChangeTokenRequest request) {
                emailChangeFacade.cancelChangeByToken(request.token());
                return ResponseEntity.noContent().build();
        }

        @PutMapping("/{id}/set-password")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Definir senha permanente", description = "Primeiro acesso: troca a senha temporária gerada na criação pela senha permanente. Exige a senha temporária como prova de posse da conta.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Senha permanente definida com sucesso"),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "401", description = "Senha temporária inválida ou sem troca pendente", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> setPermanentPassword(
                        @Parameter(description = "ID do usuário", example = "1", required = true) @PathVariable String id,
                        @RequestBody @Valid UserSetPasswordRequest request) {

                log.info("Recebida requisicao de definicao de senha permanente: userId={}", id);

                userModuleFacade.setFirstAccessPassword(id, request.temporaryPassword(), request.newPassword());

                log.info("Senha permanente definida com sucesso: userId={}", id);
                return ResponseEntity.noContent().build();
        }

        @PatchMapping("/{id}/password")
        @PreAuthorize("@userAccess.isSelf(#id, authentication) or hasRole('DEV')")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Alterar senha", description = "Altera a senha do usuario logado, validando a senha atual.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Senha alterada com sucesso"),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada invalidos ou senha atual incorreta", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Usuario nao encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> changePassword(
                        @Parameter(description = "ID do usuário", example = "1", required = true) @PathVariable String id,
                        @RequestBody @Valid ChangePasswordRequest request) {

                log.info("Recebida requisicao de alteracao de senha: userId={}", id);

                userModuleFacade.changePassword(id, request.currentPassword(), request.newPassword());

                log.info("Senha alterada com sucesso: userId={}", id);
                return ResponseEntity.noContent().build();
        }

        @PostMapping("/{id}/roles")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @PreAuthorize("hasRole('DEV')")
        @Operation(summary = "Atribuir role", description = "Atribui uma role específica ao usuário no Keycloak. Requer role DEV.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Role atribuída com sucesso"),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> assignRole(
                        @Parameter(description = "ID do usuário (Keycloak ID)", example = "123e4567-e89b-12d3-a456-426614174000", required = true) @PathVariable String id,
                        @RequestBody @Valid AssignRoleRequest request) {

                log.info("Recebida requisição de atribuição de role: userId={}, role={}", id, request.role());

                userModuleFacade.assignRole(id, request.role());

                log.info("Role {} atribuída com sucesso: userId={}", request.role(), id);
                return ResponseEntity.noContent().build();
        }

        @DeleteMapping("/{id}/roles/{role}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @PreAuthorize("hasRole('DEV')")
        @Operation(summary = "Remover role", description = "Remove uma role específica do usuário no Keycloak. Requer role DEV.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Role removida com sucesso"),
                        @ApiResponse(responseCode = "404", description = "Usuário ou role não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> removeRole(
                        @Parameter(description = "ID do usuário (Keycloak ID)", example = "123e4567-e89b-12d3-a456-426614174000", required = true) @PathVariable String id,
                        @Parameter(description = "Role a ser removida", example = "AGRONOMO", required = true) @PathVariable UserRole role) {

                log.info("Recebida requisição de remoção de role: userId={}, role={}", id, role);

                userModuleFacade.removeRole(id, role);

                log.info("Role {} removida com sucesso: userId={}", role, id);
                return ResponseEntity.noContent().build();
        }
}
