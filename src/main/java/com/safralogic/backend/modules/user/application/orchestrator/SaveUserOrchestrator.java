package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationRequest;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationResponse;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.identity.UserRollbackPort;
import com.safralogic.backend.modules.user.domain.port.notification.NotificationPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;
import com.safralogic.backend.shared.exception.BusinessException;
import com.safralogic.backend.shared.transaction.AfterCommit;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class SaveUserOrchestrator {

    private final UserSavePort userSavePort;
    private final IdentityProviderPort identityProviderPort;
    private final UserRollbackPort userRollbackPort;
    private final NotificationPort notificationPort;

    public User execute(User user) {

        String identityProviderId = null;
        User savedUser;
        String temporaryPassword;

        try {
            // Cria usuário no provedor de identidade
            IdentityProviderCreationRequest identityRequest = new IdentityProviderCreationRequest(
                    user.getUsername(), user.getEmail(), user.getFirstName(), user.getLastName());
            IdentityProviderCreationResponse identityResponse = identityProviderPort.createUser(identityRequest);

            // Extrai o ID do provedor e vincula à entidade
            identityProviderId = identityResponse.userId();
            user.assignKeycloakId(identityProviderId);

            // Persiste no banco de dados
            savedUser = userSavePort.save(user);
            temporaryPassword = identityResponse.temporaryPassword();

        } catch (BusinessException e) {
            // Já traz código, mensagem e status próprios (409, 503...): repassa sem trocar por 500.
            // Sem mensagem nem pilha acima de DEBUG: o texto do erro pode trazer o e-mail da pessoa.
            log.error("Erro ao criar usuário: causa={}, codigo={}", e.getClass().getSimpleName(), e.getErrorCode());
            undoIdentityProviderCreation(identityProviderId, user, e);
            // Depois da reversão: se ela falhou, o detalhe já sai com a falha anexada.
            log.debug("Detalhe do erro ao criar usuário", e);
            throw e;

        } catch (Exception e) {
            // A causa fica de fora da exceção: o handler a registra em WARN com a pilha, e a mensagem do banco
            // ou do Keycloak pode trazer o e-mail ("Key (user_email)=(...)"). A pilha completa vai só em DEBUG.
            log.error("Erro ao criar usuário: causa={}", e.getClass().getSimpleName());
            undoIdentityProviderCreation(identityProviderId, user, e);
            // Depois da reversão: se ela falhou, o detalhe já sai com a falha anexada.
            log.debug("Detalhe do erro ao criar usuário", e);

            throw new UserBusinessException(
                    UserErrorCode.USER_CREATION_FAILED,
                    "Erro ao criar usuário: " + e.getClass().getSimpleName(),
                    user.getEmail());
        }

        log.info("Usuário criado com sucesso: userId={}", savedUser.getKeycloakId());
        log.debug("Usuário criado com sucesso: username={}", user.getUsername());
        sendWelcomeAfterCommit(savedUser, temporaryPassword);
        return savedUser;
    }

    // Rollback que falha não pode esconder a causa original: ele é registrado em ERROR e anexado a ela como
    // suprimido. A causa só segue adiante quando é BusinessException; nos outros casos fica no log de DEBUG.
    private void undoIdentityProviderCreation(String identityProviderId, User user, Exception cause) {
        if (identityProviderId == null) {
            return;
        }
        try {
            userRollbackPort.performRollback(identityProviderId);
        } catch (RuntimeException rollbackFailure) {
            log.error("Rollback da criação falhou, o usuário pode ter ficado no provedor: identityProviderId={}",
                    identityProviderId, rollbackFailure);
            cause.addSuppressed(rollbackFailure);
        }
    }

    // O cadastro já está confirmado no banco e no Keycloak: falhar o e-mail não pode desfazê-lo
    // (a pessoa recupera a senha pelo "esqueci minha senha"). Registra sem dado pessoal: a mensagem
    // da exceção pode trazer o e-mail do destinatário.
    private void sendWelcomeAfterCommit(User savedUser, String temporaryPassword) {
        AfterCommit.run(() -> {
            try {
                notificationPort.sendWelcomeNotification(savedUser, temporaryPassword);
            } catch (RuntimeException e) {
                log.error("Usuário criado, mas o e-mail de boas-vindas falhou: userId={}, causa={}",
                        savedUser.getKeycloakId(), e.getClass().getSimpleName());
            }
        });
    }
}
