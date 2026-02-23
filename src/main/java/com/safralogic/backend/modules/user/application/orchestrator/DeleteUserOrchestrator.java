package com.safralogic.backend.modules.user.application.orchestrator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserDeletePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class DeleteUserOrchestrator {

    private final UserDeletePort userDeletePort;
    private final IdentityProviderPort identityProviderPort;

    @Transactional
    public void execute(User user) {

        // Remove do provedor de identidade primeiro (operação externa)
        identityProviderPort.deleteUser(user.getKeycloakId());

        // Remove do banco de dados
        userDeletePort.deleteByKeycloakId(user.getKeycloakId());

        log.info("Usuário deletado com sucesso: userId={}, username={}", user.getKeycloakId(), user.getUsername());
    }
}
