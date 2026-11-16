package com.safralogic.backend.modules.user.api.controller;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.safralogic.backend.modules.user.api.dto.request.ForgotPasswordRequest;
import com.safralogic.backend.modules.user.api.dto.request.LoginRequest;
import com.safralogic.backend.modules.user.api.dto.request.RefreshTokenRequest;
import com.safralogic.backend.modules.user.api.dto.request.ResetPasswordRequest;
import com.safralogic.backend.modules.user.api.dto.response.LoginResponse;
import com.safralogic.backend.modules.user.application.facade.AuthFacade;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Controller de autenticação.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Endpoints de autenticação")
public class AuthController {

        /**
         * Pede ao navegador que apague o que guardou da origem da API ao sair (OWASP: o conteúdo
         * protegido não pode sobrar depois do logout; MDN, exemplo "Sign out of a website").
         * Vale só para a origem desta resposta: a memória da tela, que roda em outra origem, quem
         * apaga é o próprio front ao sair. App nativo ignora o cabeçalho.
         */
        static final String CLEAR_SITE_DATA_ON_LOGOUT = "\"cache\", \"cookies\", \"storage\"";

        private final AuthFacade authFacade;

        @PostMapping("/login")
        @Operation(summary = "Realiza login", description = "Autentica o usuário e retorna tokens de acesso")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Login realizado com sucesso"),
                        @ApiResponse(responseCode = "428", description = "Senha temporária detectada, troca de senha obrigatória"),
                        @ApiResponse(responseCode = "401", description = "Credenciais inválidas")
        })
        public ResponseEntity<LoginResponse> login(@RequestBody @Valid LoginRequest request) {
                log.info("Recebida requisição de login");
                return switch (authFacade.login(request.username(), request.password(), Boolean.TRUE.equals(request.offlineAccess()))) {
                        case AuthLoginResult.Success(var accessToken, var refreshToken, var expiresIn) -> {
                                log.info("Login realizado com sucesso");
                                yield ResponseEntity.ok(LoginResponse.success(accessToken, refreshToken, expiresIn));
                        }
                        case AuthLoginResult.PasswordChangeRequired(var userId) -> {
                                log.info("Senha temporária detectada");
                                yield ResponseEntity.status(HttpStatus.PRECONDITION_REQUIRED)
                                                .body(LoginResponse.passwordChangeRequired(userId));
                        }
                };
        }

        @PostMapping("/refresh-token")
        @Operation(summary = "Atualizar token", description = "Renova o token de acesso usando o refresh token")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Token renovado com sucesso"),
                        @ApiResponse(responseCode = "401", description = "Refresh token inválido ou expirado")
        })
        public ResponseEntity<LoginResponse> refreshToken(@RequestBody @Valid RefreshTokenRequest request) {
                log.info("Recebida requisição de refresh token");

                AuthTokenResult result = authFacade.refreshToken(request.refreshToken());

                log.info("Token renovado com sucesso");
                return ResponseEntity.ok(
                                LoginResponse.success(
                                                result.accessToken(),
                                                result.refreshToken(),
                                                result.expiresIn()));
        }

        @PostMapping("/forgot-password")
        @Operation(summary = "Solicitar recuperação de senha", description = "Gera um código de recuperação e envia para o email")
        @ApiResponse(responseCode = "200", description = "Solicitação processada com sucesso")
        public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
                log.info("Recebida requisicao de recuperacao de senha");

                authFacade.requestPasswordRecovery(request.email());

                log.info("Recuperacao de senha processada com sucesso");
                return ResponseEntity.ok().build();
        }

        @PostMapping("/reset-password")
        @Operation(summary = "Redefinir senha", description = "Redefine a senha permanente usando o código de recuperação")
        @ApiResponse(responseCode = "200", description = "Senha redefinida com sucesso")
        public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
                log.info("Recebida requisicao de redefinicao de senha");

                authFacade.resetPassword(request.email(), request.code(), request.newPassword());

                log.info("Senha redefinida com sucesso");
                return ResponseEntity.ok().build();
        }

        @PostMapping("/logout")
        @Operation(summary = "Realiza logout", description = "Invalida o refresh token do usuário autenticado")
        @ApiResponses({
                        @ApiResponse(responseCode = "200", description = "Logout realizado com sucesso"),
                        @ApiResponse(responseCode = "401", description = "Token de acesso inválido ou ausente")
        })
        public ResponseEntity<Void> logout(@RequestBody @Valid RefreshTokenRequest request) {
                log.info("Recebida requisição de logout");

                authFacade.logout(request.refreshToken());

                log.info("Logout realizado com sucesso");
                return ResponseEntity.ok().header("Clear-Site-Data", CLEAR_SITE_DATA_ON_LOGOUT).build();
        }

        @org.springframework.web.bind.annotation.GetMapping("/check")
        @Operation(summary = "Verificar status", description = "Verifica se o token atual é válido")
        public ResponseEntity<Void> check() {
                return ResponseEntity.ok().build();
        }
}
