package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserInitialPasswordService {

    private final IdentityProviderPort identityProviderPort;
    private final UserFindPort userFindPort;

    public void setInitialPassword(String username, String newPassword) {
        log.info("Definindo senha inicial para usuario.");
        log.debug("Processando definicao de senha inicial para username={}", username);

        String keycloakId = userFindPort.findIdByUsername(username);

        identityProviderPort.setPermanentPassword(keycloakId, newPassword);
        log.info("Senha inicial definida com sucesso.");
        log.debug("Senha inicial definida para username={}", username);
    }
}
