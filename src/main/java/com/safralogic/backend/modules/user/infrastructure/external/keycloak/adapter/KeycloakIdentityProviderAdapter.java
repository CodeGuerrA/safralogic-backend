package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationRequest;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationResponse;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin.*;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.request.KeycloakUserCreationRequest;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.dto.response.KeycloakUserResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter que implementa o port de Identity Provider utilizando Keycloak.
 * Adapta a interface do domínio para o sistema externo Keycloak.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakIdentityProviderAdapter implements IdentityProviderPort {

    private final KeycloakUserCreator keycloakUserCreator;
    private final KeycloakUserDeleter keycloakUserDeleter;
    private final KeycloakUserReactivator keycloakUserReactivator;
    private final KeycloakUserUpdater keycloakUserUpdater;
    private final KeycloakPermanentPassword keycloakPermanentPassword;

    @Override
    public IdentityProviderCreationResponse createUser(IdentityProviderCreationRequest request) {
        log.debug("Adapter: Criando usuario no identity provider: username={}", request.username());
        KeycloakUserCreationRequest keycloakRequest = new KeycloakUserCreationRequest(
                request.username(), request.email(), request.firstName(), request.lastName());
        KeycloakUserResponse keycloakResponse = keycloakUserCreator.createKeycloakUser(keycloakRequest);
        log.info("Adapter: Usuario criado no identity provider: keycloakId={}", keycloakResponse.userId());
        return new IdentityProviderCreationResponse(keycloakResponse.userId(), keycloakResponse.temporaryPassword());
    }

    @Override
    public void deactivateUser(String userId) {
        log.info("Adapter: Desativando usuario no identity provider: userId={}", userId);
        keycloakUserDeleter.deactivateUser(userId);
        log.info("Adapter: Usuario desativado no identity provider: userId={}", userId);
    }

    @Override
    public void deleteUser(String userId) {
        log.info("Adapter: Apagando usuario no identity provider: userId={}", userId);
        keycloakUserDeleter.deleteUser(userId);
        log.info("Adapter: Usuario apagado no identity provider: userId={}", userId);
    }

    @Override
    public void reactivateUser(String userId) {
        log.info("Adapter: Reativando usuario no identity provider: userId={}", userId);
        keycloakUserReactivator.reactivateUser(userId);
        log.info("Adapter: Usuario reativado no identity provider: userId={}", userId);
    }

    @Override
    public void updateUser(String userId, String email) {
        log.info("Adapter: Atualizando usuario no identity provider: userId={}", userId);
        keycloakUserUpdater.updateEmail(userId, email);
        log.info("Adapter: Usuario atualizado no identity provider: userId={}", userId);
    }

    @Override
    public void setPermanentPassword(String userId, String newPassword) {
        log.info("Adapter: Definindo senha permanente no identity provider: userId={}", userId);
        keycloakPermanentPassword.setPermanentPassword(userId, newPassword);
        log.info("Adapter: Senha permanente definida no identity provider: userId={}", userId);
    }

    @Override
    public boolean endAllSessions(String userId) {
        log.info("Adapter: Encerrando sessoes no identity provider: userId={}", userId);
        return keycloakPermanentPassword.endAllSessions(userId);
    }
}
