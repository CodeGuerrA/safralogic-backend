package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.validator.UserValidator;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserPermanentPasswordService {

    private final UserValidator userValidator;
    private final IdentityProviderPort identityProviderPort;

    public void setPermanentPassword(String userId, String newPassword) {
        log.info("Iniciando definicao de senha permanente.");
        log.debug("userId={}", userId);

        String keycloakId = userId;

        userValidator.validateExistence(keycloakId);

        identityProviderPort.setPermanentPassword(keycloakId, newPassword);

        log.info("Senha permanente definida com sucesso.");
        log.debug("Senha definida para userId={}", userId);
    }
}
