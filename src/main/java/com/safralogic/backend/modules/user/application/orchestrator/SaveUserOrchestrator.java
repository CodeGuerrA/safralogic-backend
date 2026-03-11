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

        try {
            // Cria usuário no provedor de identidade
            IdentityProviderCreationRequest identityRequest = new IdentityProviderCreationRequest(
                    user.getUsername(), user.getEmail(), user.getFirstName(), user.getLastName());
            IdentityProviderCreationResponse identityResponse = identityProviderPort.createUser(identityRequest);

            // Extrai o ID do provedor e vincula à entidade
            identityProviderId = identityResponse.userId();
            user.assignKeycloakId(identityProviderId);

            // Persiste no banco de dados
            User savedUser = userSavePort.save(user);

            // Envia e-mail de boas-vindas com a senha temporária
            notificationPort.sendWelcomeNotification(savedUser, identityResponse.temporaryPassword());

            log.info("Usuário criado com sucesso: username={}", user.getUsername());
            return savedUser;

        } catch (Exception e) {
            log.error("Erro ao criar usuário: username={}, erro={}", user.getUsername(), e.getMessage(), e);

            if (identityProviderId != null) {
                userRollbackPort.performRollback(identityProviderId, user.getUsername());
            }

            throw new UserBusinessException(
                    UserErrorCode.USER_CREATION_FAILED,
                    "Erro ao criar usuário: " + e.getMessage(),
                    user.getEmail(),
                    e);
        }
    }
}
