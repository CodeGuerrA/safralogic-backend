package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import com.safralogic.backend.shared.exception.BusinessException;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.identity.UserRollbackPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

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
            // Apagar, não desabilitar: o usuário desabilitado seguraria e-mail e username e travaria o recadastro.
            identityProviderPort.deleteUser(identityProviderId);
            log.info("Rollback concluido com sucesso: username={}", username);
        } catch (BusinessException e) {
            log.error("Falha no rollback: identityProviderId={}, username={}", identityProviderId, username, e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_ROLLBACK_FAILED,
                    "Falha ao executar rollback no provedor de identidade",
                    identityProviderId, e);
        }
    }
}
