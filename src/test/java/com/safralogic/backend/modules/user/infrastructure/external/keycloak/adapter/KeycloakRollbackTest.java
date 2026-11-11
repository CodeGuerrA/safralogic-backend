package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;

/**
 * Desfazer um cadastro apaga o usuário no Keycloak. Só desabilitar deixaria o e-mail e o username presos
 * para sempre, e a nova tentativa de cadastro falharia.
 */
class KeycloakRollbackTest {

    private final IdentityProviderPort identity = mock(IdentityProviderPort.class);
    private final KeycloakRollback rollback = new KeycloakRollback(identity);

    @Test
    void rollbackOfACreationDeletesTheUser_insteadOfJustDisablingIt() {
        rollback.performRollback("kc-1", "ana.souza");

        verify(identity).deleteUser("kc-1");
        verify(identity, never()).deactivateUser("kc-1");
    }
}
