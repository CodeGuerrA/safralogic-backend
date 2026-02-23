package com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory;

import org.keycloak.representations.idm.CredentialRepresentation;
import org.springframework.stereotype.Component;

/**
 * Factory para criacao de credenciais do Keycloak.
 */
@Component
public class CredentialFactory {

    public CredentialRepresentation createPassword(String password, boolean temporary) {
        CredentialRepresentation credential = new CredentialRepresentation();
        credential.setType(CredentialRepresentation.PASSWORD);
        credential.setValue(password);
        credential.setTemporary(temporary);
        return credential;
    }

    public CredentialRepresentation createTemporaryPassword(String password) {
        return createPassword(password, true);
    }

    public CredentialRepresentation createPermanentPassword(String password) {
        return createPassword(password, false);
    }
}
