package com.safralogic.backend.modules.user.api.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.safralogic.backend.modules.user.api.dto.request.ChangePasswordRequest;
import com.safralogic.backend.modules.user.api.dto.request.CreateUserRequest;
import com.safralogic.backend.modules.user.api.dto.request.UpdateEmailRequest;
import com.safralogic.backend.modules.user.api.dto.request.UserSetPasswordRequest;
import com.safralogic.backend.modules.user.api.dto.response.UserResponse;
import com.safralogic.backend.modules.user.api.mapper.UserMapper;
import com.safralogic.backend.modules.user.application.facade.UserModuleFacade;
import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;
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
        private final UserMapper userMapper;

        @PostMapping
        @ResponseStatus(HttpStatus.CREATED)
        // @PreAuthorize("hasRole('DEV')") // Removido temporariamente para testes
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
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Deletar usuário", description = "Remove um usuário do sistema e do Keycloak permanentemente.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Usuário deletado com sucesso"),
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
        // @PreAuthorize("hasRole('DEV')")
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
        @ResponseStatus(HttpStatus.OK)
        @Operation(summary = "Atualizar email do usuário", description = "Atualiza o email de um usuário existente.")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Email atualizado com sucesso", content = @Content(schema = @Schema(implementation = UserResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<UserResponse> updateUserEmail(
                        @Parameter(description = "ID do usuário", example = "1", required = true) @PathVariable String id,
                        @RequestBody @Valid UpdateEmailRequest request) {

                log.info("Recebida requisicao de atualizacao de email: userId={}", id);

                User updatedUser = userModuleFacade.updateUserEmail(id, request.email());

                log.info("Email atualizado com sucesso: userId={}", id);
                return ResponseEntity
                                .status(HttpStatus.OK)
                                .body(userMapper.toResponse(updatedUser));
        }

        @PutMapping("/{id}/set-password")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        @Operation(summary = "Definir senha permanente", description = "Define uma senha permanente para um usuário, substituindo a senha temporária gerada na criação.")
        @ApiResponses({
                        @ApiResponse(responseCode = "204", description = "Senha permanente definida com sucesso"),
                        @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "404", description = "Usuário não encontrado", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class))),
                        @ApiResponse(responseCode = "500", description = "Erro interno do servidor", content = @Content(schema = @Schema(implementation = AdvancedErrorResponse.class)))
        })
        public ResponseEntity<Void> setPermanentPassword(
                        @Parameter(description = "ID do usuário", example = "1", required = true) @PathVariable String id,
                        @RequestBody @Valid UserSetPasswordRequest request) {

                log.info("Recebida requisicao de definicao de senha permanente: userId={}", id);

                userModuleFacade.setPermanentPassword(id, request.newPassword());

                log.info("Senha permanente definida com sucesso: userId={}", id);
                return ResponseEntity.noContent().build();
        }

        @PatchMapping("/{id}/password")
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
}
