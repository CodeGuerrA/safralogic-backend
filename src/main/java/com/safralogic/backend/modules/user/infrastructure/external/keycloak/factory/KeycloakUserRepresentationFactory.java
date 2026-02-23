package com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory;

import java.util.List;

import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.request.KeycloakUserCreationRequest;

import lombok.RequiredArgsConstructor;

/**
 * Factory para construcao de representacoes de usuario do Keycloak.
 */
@Component
@RequiredArgsConstructor
public class KeycloakUserRepresentationFactory {

    private final CredentialFactory credentialFactory;

    public UserRepresentation buildUserRepresentation(KeycloakUserCreationRequest request, String password) {

        UserRepresentation user = new UserRepresentation();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setEnabled(true);
        user.setCredentials(List.of(credentialFactory.createTemporaryPassword(password)));
        return user;
    }
}
