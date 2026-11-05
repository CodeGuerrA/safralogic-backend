package com.safralogic.backend.modules.user.application.facade;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.service.auth.UserLogout;
import com.safralogic.backend.modules.user.application.service.auth.UserTokenRefresher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryDispatcher;
import com.safralogic.backend.modules.user.application.service.recovery.PasswordRecoveryValidationService;
import com.safralogic.backend.modules.user.application.service.user.UserPermanentPasswordService;
import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

/**
 * Implementação da Facade de autenticação.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthFacadeImpl implements AuthFacade {

    private final UserAuthenticator userAuthenticator;
    private final UserTokenRefresher userTokenRefresher;
    private final PasswordRecoveryDispatcher passwordRecoveryDispatcher;
    private final PasswordRecoveryValidationService passwordRecoveryValidationService;
    private final UserFindPort userFindPort;
    private final UserPermanentPasswordService userPermanentPasswordService;
    private final UserLogout userLogout;

    @Override
    public AuthLoginResult login(String username, String password, boolean offlineAccess) {
        log.info("Facade: Executando operação de login");
        try {
            AuthTokenResult tokens = userAuthenticator.authenticate(username, password, offlineAccess);
            return new AuthLoginResult.Success(tokens.accessToken(), tokens.refreshToken(), tokens.expiresIn());
        } catch (UserBusinessException ex) {
            if (ex.getUserErrorCode() == UserErrorCode.MANDATORY_PASSWORD_CHANGE) {
                log.info("Facade: Senha temporária detectada, buscando userId");
                log.debug("Login informado: {}", username); // PII: login só em debug, conforme Pilar 8
                String userId = userFindPort.findIdByLogin(username);
                return new AuthLoginResult.PasswordChangeRequired(userId);
            }
            throw ex;
        }
    }

    @Override
    public AuthTokenResult refreshToken(String refreshToken) {
        log.info("Facade: Executando operação de refresh token");
        return userTokenRefresher.refresh(refreshToken);
    }

    @Override
    public void requestPasswordRecovery(String email) {
        log.info("Facade: Solicitando recuperação de senha");
        log.debug("Email para recuperação: {}", email);

        // Anti-enumeração (OWASP): e-mail desconhecido responde igual ao conhecido (200,
        // nada enviado). Tudo o que o e-mail conhecido faz além da consulta (código no
        // Redis, envio) roda em segundo plano, então a requisição não espera por isso.
        // A consulta ao banco é igual nos dois caminhos. Se a fila recusar a tarefa
        // (TaskRejectedException), só registra: erro aqui denunciaria a conta.
        userFindPort.findByEmail(email).ifPresentOrElse(user -> {
            try {
                passwordRecoveryDispatcher.dispatch(user, email);
            } catch (RuntimeException e) {
                log.error("Recuperação de senha não enfileirada: {}", e.getMessage(), e);
            }
        }, () -> {
            log.info("Recuperação de senha solicitada para e-mail sem conta; nada enviado");
            log.debug("Email sem conta: {}", email); // PII: e-mail só em debug, conforme Pilar 8
        });
    }

    @Override
    public void resetPassword(String email, String code, String newPassword) {
        log.info("Facade: Redefinindo senha");
        log.debug("Email para redefinição: {}", email);

        boolean isValid = passwordRecoveryValidationService.validate(email, code);
        if (!isValid) {
            throw new UserBusinessException(UserErrorCode.RECOVERY_CODE_INVALID, "Código de recuperação inválido", email);
        }

        var user = userFindPort.findByEmail(email)
                .orElseThrow(
                        () -> new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, 
                                "Usuário não encontrado com email: " + email, email));

        userPermanentPasswordService.setPermanentPassword(user.getKeycloakId(), newPassword);
    }

    @Override
    public void logout(String refreshToken) {
        log.info("Facade: Executando operação de logout");
        userLogout.logout(refreshToken);
    }
}
