package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateUserOrchestrator {

    private final UserSavePort userSavePort;
    private final IdentityProviderPort identityProviderPort;

    @Transactional
    public void execute(User user) {

        // Inativa no provedor de identidade primeiro (operação externa)
        identityProviderPort.deactivateUser(user.getKeycloakId());

        // Inativa o usuário no domínio e salva
        user.deactivate();
        userSavePort.save(user);

        log.info("Usuário desativado com sucesso (soft delete): userId={}, username={}", user.getKeycloakId(),
                user.getUsername());
    }
}
