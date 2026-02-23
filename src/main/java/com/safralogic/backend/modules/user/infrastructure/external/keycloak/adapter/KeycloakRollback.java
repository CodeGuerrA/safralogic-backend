package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.identity.UserRollbackPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakRollbackException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakRollback implements UserRollbackPort {

    private final IdentityProviderPort identityProviderPort;

    @Override
    public void performRollback(String identityProviderId, String username) {
        log.info("Iniciando rollback no provedor de identidade: identityProviderId={}, username={}", identityProviderId,
                username);

        try {
            identityProviderPort.deactivateUser(identityProviderId);
            log.info("Rollback concluido com sucesso: username={}", username);
        } catch (KeycloakException e) {
            log.error("Falha no rollback: identityProviderId={}, username={}", identityProviderId, username, e);
            throw new KeycloakRollbackException("Falha ao executar rollback no provedor de identidade",
                    identityProviderId, e);
        }
    }
}
