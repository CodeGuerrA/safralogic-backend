package com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.ws.rs.WebApplicationException;

import org.keycloak.admin.client.Keycloak;
import org.keycloak.representations.idm.RoleRepresentation;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.config.KeycloakPropertiesClient;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakErrorCode;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakRoleCleaner {

    private static final Set<String> MANAGED_ROLE_NAMES = Arrays.stream(UserRole.values())
            .map(Enum::name)
            .collect(Collectors.toUnmodifiableSet());

    private final Keycloak keycloakAdminClient;
    private final KeycloakPropertiesClient keycloakPropertiesClient;
    private final KeycloakRoleFinder keycloakRoleFinder;

    /**
     * Remove os papéis que a aplicação gerencia (UserRole). As roles padrão do realm (default-roles-*,
     * offline_access, uma_authorization) ficam: sem offline_access o aplicativo perde a sessão offline.
     */
    public void removeAllRealmRoles(String keycloakUserId) {
        log.info("Removendo as roles de sistema do usuario no Keycloak");
        log.debug("keycloakUserId={}", keycloakUserId);

        try {
            List<RoleRepresentation> currentRoles = keycloakRoleFinder.findUserRealmRoles(keycloakUserId).stream()
                    .filter(role -> MANAGED_ROLE_NAMES.contains(role.getName()))
                    .toList();

            if (currentRoles.isEmpty()) {
                log.info("Usuario nao possui roles de sistema para remover");
                return;
            }

            keycloakAdminClient
                    .realm(keycloakPropertiesClient.realm())
                    .users()
                    .get(keycloakUserId)
                    .roles()
                    .realmLevel()
                    .remove(currentRoles);

            log.info("Roles de sistema removidas com sucesso: quantidade={}", currentRoles.size());
        } catch (WebApplicationException e) {
            log.error("Erro ao remover todas as roles no Keycloak", e);
            throw new KeycloakException(KeycloakErrorCode.KEYCLOAK_ROLE_ERROR,
                    "Erro ao remover todas as roles no Keycloak", keycloakUserId, e);
        }
    }
}
