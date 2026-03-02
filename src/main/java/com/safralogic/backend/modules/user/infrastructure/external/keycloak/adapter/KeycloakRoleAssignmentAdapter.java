package com.safralogic.backend.modules.user.infrastructure.external.keycloak.adapter;

import java.util.List;

import org.keycloak.representations.idm.RoleRepresentation;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.RoleAssignmentException;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.domain.port.identity.UserRoleAssignmentPort;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin.KeycloakRoleAssigner;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin.KeycloakRoleCleaner;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin.KeycloakRoleFinder;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.admin.KeycloakRoleRemover;
import com.safralogic.backend.modules.user.infrastructure.external.keycloak.exception.KeycloakRoleException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adapter que implementa UserRoleAssignmentPort usando Keycloak.
 * Delega operacoes para KeycloakRoleAssigner.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KeycloakRoleAssignmentAdapter implements UserRoleAssignmentPort {

    private final KeycloakRoleAssigner keycloakRoleAssigner;
    private final KeycloakRoleRemover keycloakRoleRemove;
    private final KeycloakRoleFinder keycloakRoleFinder;
    private final KeycloakRoleCleaner keycloakRoleCleaner;

    @Override
    public void assignRole(String keycloakUserId, UserRole role) {
        try {
            keycloakRoleAssigner.assignRealmRole(keycloakUserId, role);
        } catch (KeycloakRoleException e) {
            log.error("Falha ao atribuir role {}", role, e);
            throw new RoleAssignmentException("Falha ao atribuir role", keycloakUserId, role, e);
        }
    }

    @Override
    public void removeRole(String keycloakUserId, UserRole role) {
        try {
            keycloakRoleRemove.removeRealmRole(keycloakUserId, role);
        } catch (KeycloakRoleException e) {
            log.error("Falha ao remover role {}", role, e);
            throw new RoleAssignmentException("Falha ao remover role", keycloakUserId, role, e);
        }
    }

    @Override
    public List<String> getUserRoles(String keycloakUserId) {
        return keycloakRoleFinder.findUserRealmRoles(keycloakUserId)
                .stream()
                .map(RoleRepresentation::getName)
                .toList();
    }

    @Override
    public void removeAllRoles(String keycloakUserId) {
        keycloakRoleCleaner.removeAllRealmRoles(keycloakUserId);
    }
}
