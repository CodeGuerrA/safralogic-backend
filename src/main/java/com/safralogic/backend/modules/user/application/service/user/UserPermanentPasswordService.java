package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.validator.UserPasswordValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Define a senha do primeiro acesso. A rota é pública (o usuário ainda não tem
 * token), então exige a senha temporária como prova de posse da conta (SEC-03):
 * ela é aceita só quando o login com ela cai em "troca obrigatória". Toda recusa
 * responde como credencial inválida, sem revelar se a conta existe ou se já tem
 * senha definitiva.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserPermanentPasswordService {

    private final UserFindPort userFindPort;
    private final UserAuthenticator userAuthenticator;
    private final UserPasswordValidator userPasswordValidator;
    private final IdentityProviderPort identityProviderPort;

    /** Primeiro acesso, pela rota pública: exige a senha temporária como prova. */
    public void setFirstAccessPassword(String userId, String temporaryPassword, String newPassword) {
        log.info("Iniciando definicao de senha do primeiro acesso.");
        log.debug("userId={}", userId);

        User user = userFindPort.findByKeycloakId(userId).orElseThrow(() -> invalidProof(userId));
        requirePendingTemporaryPassword(user, temporaryPassword);
        userPasswordValidator.validatePasswordChange(temporaryPassword, newPassword, user.getEmail());

        setPermanentPassword(userId, newPassword);
    }

    /** Fluxos em que a posse já foi provada antes (código de recuperação). */
    public void setPermanentPassword(String keycloakId, String newPassword) {
        identityProviderPort.setPermanentPassword(keycloakId, newPassword);
        log.info("Senha permanente definida com sucesso.");
    }

    private void requirePendingTemporaryPassword(User user, String temporaryPassword) {
        try {
            userAuthenticator.authenticate(user.getEmail(), temporaryPassword);
        } catch (UserBusinessException e) {
            if (e.getUserErrorCode() == UserErrorCode.MANDATORY_PASSWORD_CHANGE) {
                return;
            }
            throw invalidProof(user.getKeycloakId());
        }
        // Login completo: a conta já tem senha definitiva, e a troca passa pela rota autenticada.
        throw invalidProof(user.getKeycloakId());
    }

    private static UserBusinessException invalidProof(String userId) {
        log.warn("Senha permanente recusada: prova de primeiro acesso invalida. userId={}", userId);
        return new UserBusinessException(UserErrorCode.AUTHENTICATION_FAILED,
                "Senha temporária inválida ou sem troca pendente", null);
    }
}
