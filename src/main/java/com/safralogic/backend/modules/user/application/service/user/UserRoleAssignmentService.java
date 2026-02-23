package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.validator.UserRoleValidator;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.domain.port.identity.UserRoleAssignmentPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service responsavel por atribuir roles a usuarios.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRoleAssignmentService {

    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserRoleValidator userRoleValidator;

    public void assignRole(String keycloakId, UserRole role) {
        log.info("Service: Atribuindo role {}", role);
        log.debug("keycloakId={}", keycloakId);

        userRoleValidator.validateUserExists(keycloakId);
        userRoleValidator.validateUserHasNoSystemRole(keycloakId, role);

        userRoleAssignmentPort.removeAllRoles(keycloakId);
        userRoleAssignmentPort.assignRole(keycloakId, role);
        log.info("Role {} atribuida com sucesso", role);
    }
}
