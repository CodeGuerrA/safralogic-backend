package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;

import org.keycloak.admin.client.CreatedResponseUtil;
import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.UserRepresentation;
import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.request.KeycloakUserCreationRequest;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.response.KeycloakUserResponse;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.factory.KeycloakUserRepresentationFactory;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class KeycloakUserCreator {

    private static final String NO_ERROR_DETAILS = "Sem detalhes";

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;
    private final TemporaryPasswordGenerator temporaryPasswordGenerator;
    private final KeycloakUserRepresentationFactory keycloakUserRepresentationFactory;

    public KeycloakUserResponse createKeycloakUser(KeycloakUserCreationRequest request) {

        log.info("Iniciando criacao de usuario no Keycloak: username={}", request.username());

        String tempPassword = temporaryPasswordGenerator.generate();
        UserRepresentation user = keycloakUserRepresentationFactory.buildUserRepresentation(request, tempPassword);

        Response userCreationResponse = null;
        try {
            userCreationResponse = keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .create(user);

            if (userCreationResponse.getStatus() != Response.Status.CREATED.getStatusCode()) {
                String errorBody = userCreationResponse.hasEntity()
                        ? userCreationResponse.readEntity(String.class)
                        : NO_ERROR_DETAILS;
                log.error("Falha ao criar usuario no Keycloak: username={}, status={}, erro={}",
                        request.username(), userCreationResponse.getStatus(), errorBody);
                throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED,
                        "Falha ao criar usuario no Keycloak: HTTP " + userCreationResponse.getStatus() + " - "
                                + errorBody, request.username());
            }

            String keycloakUserId = CreatedResponseUtil.getCreatedId(userCreationResponse);
            log.info("Usuario criado com sucesso no Keycloak: username={}, keycloakId={}", request.username(),
                    keycloakUserId);

            return new KeycloakUserResponse(keycloakUserId, tempPassword);

        } catch (WebApplicationException e) {
            log.error("Erro de comunicacao com Keycloak ao criar usuario: username={}, erro={}",
                    request.username(), e.getMessage(), e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_USER_CREATION_FAILED, "Erro de comunicacao com Keycloak: " + e.getMessage(), null, e);

        } finally {
            if (userCreationResponse != null) {
                userCreationResponse.close();
            }
        }
    }
}
