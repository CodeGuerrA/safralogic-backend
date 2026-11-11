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
public class ReactivateUserOrchestrator {

    private final UserSavePort userSavePort;
    private final IdentityProviderPort identityProviderPort;

    @Transactional
    public void execute(User user) {

        // Reativa no provedor de identidade primeiro (operação externa)
        identityProviderPort.reactivateUser(user.getKeycloakId());
        // Se o banco falhar, o usuário não pode ficar habilitado no Keycloak e inativo no sistema.
        AfterTransaction.rollback("reativação do userId=" + user.getKeycloakId(),
                () -> identityProviderPort.deactivateUser(user.getKeycloakId()));

        // Reativa o usuário no domínio e salva
        user.reactivate();
        userSavePort.save(user);

        log.info("Usuário reativado com sucesso (revertendo soft delete): userId={}, username={}", user.getKeycloakId(),
                user.getUsername());
    }
}
