package com.safralogic.backend.modules.user.application.validator;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.exception.RoleAssignmentException;
import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.domain.port.identity.UserRoleAssignmentPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserRoleValidator {

    private static final Set<String> SYSTEM_ROLE_NAMES = buildSystemRoleNames();

    private final UserFindPort userFindPort;
    private final UserRoleAssignmentPort userRoleAssignmentPort;

    private static Set<String> buildSystemRoleNames() {
        Set<String> roleNames = new HashSet<>();
        for (UserRole role : EnumSet.allOf(UserRole.class)) {
            roleNames.add(role.name());
        }
        return Set.copyOf(roleNames);
    }

    public void validateUserExists(String keycloakId) {
        userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuario nao encontrado",
                        keycloakId));
    }

    public void validateUserHasNoSystemRole(String keycloakId) {
        List<String> currentRoles = userRoleAssignmentPort.getUserRoles(keycloakId);

        for (String currentRole : currentRoles) {
            if (SYSTEM_ROLE_NAMES.contains(currentRole)) {
                log.warn("Usuario ja possui um cargo do sistema atribuido");
                throw new RoleAssignmentException(UserErrorCode.ROLE_ASSIGNMENT_FAILED,
                        "Usuario ja possui um cargo atribuido. Nao e possivel adicionar outro", keycloakId);
            }
        }
    }
}
