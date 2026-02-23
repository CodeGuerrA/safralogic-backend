package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.application.exception.UserException;
import com.safralogic.backend.modules.user.application.service.user.UserEmailUpdateService;
import com.safralogic.backend.modules.user.application.service.user.UserFinderService;
import com.safralogic.backend.modules.user.application.validator.EmailUpdateValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateUserOrchestrator {

    private final UserFinderService userFinder;
    private final EmailUpdateValidator emailUpdateValidator;
    private final UserEmailUpdateService userUpdate;
    private final IdentityProviderPort identityProviderPort;

    @Transactional
    public User execute(String userId, String email) {

        // Busca e valida a existência do usuário
        User user = userFinder.findById(userId);
        String previousEmail = user.getEmail();

        // Valida regras de negócio do email
        emailUpdateValidator.validate(user, email);

        // Atualiza no provedor de identidade primeiro (operação externa)
        identityProviderPort.updateUser(user.getKeycloakId(), email);

        try {
            // Atualiza no banco de dados
            User updatedUser = userUpdate.updateEmail(userId, email);

            log.info("Email do usuário atualizado com sucesso: userId={}", userId);
            return updatedUser;

        } catch (UserException ex) {
            log.error("Falha ao atualizar email no banco, revertendo Keycloak: userId={}", userId, ex);
            identityProviderPort.updateUser(user.getKeycloakId(), previousEmail);
            throw ex;
        }
    }
}
