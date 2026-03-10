package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.domain.port.identity.UserRoleAssignmentPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserSavePort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service responsavel por remover roles de usuarios.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserRoleRemoverService {

    private final UserRoleAssignmentPort userRoleAssignmentPort;
    private final UserFindPort userFindPort;
    private final UserSavePort userSavePort;

    /**
     * Remove uma role de um usuario, validando previamente sua existencia.
     *
     * @param keycloakId identificador do usuario no provedor de identidade
     * @param role       role a ser removida do usuario
     */
    public void removeRole(String keycloakId, UserRole role) {
        log.info("Service: Removendo role {} para o usuario {}", role, keycloakId);

        // 1. Busca e valida usuario
        User user = userFindPort.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuario nao encontrado",
                        keycloakId));

        // 2. Remove no Keycloak
        userRoleAssignmentPort.removeRole(keycloakId, role);

        // 3. Atualiza localmente se for a role ativa
        if (role.equals(user.getRole())) {
            user.updateRole(null);
            userSavePort.save(user);
            log.info("Cargo limpo localmente para o usuario {}", keycloakId);
        }

        log.info("Role {} removida com sucesso para o usuario {}", role, keycloakId);
    }
}
