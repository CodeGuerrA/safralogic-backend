package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.validator.UserRoleValidator;
import com.safralogic.backend.modules.user.domain.enums.UserRole;
import com.safralogic.backend.modules.user.domain.port.identity.UserRoleAssignmentPort;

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
    private final UserRoleValidator userRoleValidator;

    /**
     * Remove uma role de um usuario, validando previamente sua existencia.
     *
     * @param keycloakId identificador do usuario no provedor de identidade
     * @param role role a ser removida do usuario
     */
    public void removeRole(String keycloakId, UserRole role) {
        log.info("Service: Removendo role {}", role);
        log.debug("keycloakId={}", keycloakId);

        userRoleValidator.validateUserExists(keycloakId);

        userRoleAssignmentPort.removeRole(keycloakId, role);
        log.info("Role {} removida com sucesso", role);
    }
}
