package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.application.validator.UserRoleValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.domain.port.identity.UserRoleAssignmentPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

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
    private final UserFindPort userFindPort;
    private final UserSavePort userSavePort;

    public void assignRole(String keycloakId, UserRole role) {
        log.info("Service: Atribuindo role {} para o usuario {}", role, keycloakId);

        // 1. Busca o usuário localmente
        User user = userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuario nao encontrado",
                        keycloakId));

        // 2. Valida se o usuario ja possui roles do sistema
        userRoleValidator.validateUserHasNoSystemRole(keycloakId);

        // 3. Atualiza no Keycloak (Garante apenas a nova role)
        userRoleAssignmentPort.removeAllRoles(keycloakId);
        userRoleAssignmentPort.assignRole(keycloakId, role);

        // 4. Atualiza localmente
        user.updateRole(role);
        userSavePort.save(user);

        log.info("Role {} atribuida com sucesso localmente e no Keycloak para o usuario {}", role, keycloakId);
    }
}
