package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.application.service.auth.UserAuthenticator;
import com.safralogic.backend.modules.user.application.validator.UserPasswordValidator;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.identity.IdentityProviderPort;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

/**
 * Service responsável pela alteração de senha do usuário logado.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserPasswordChangeService {

    private final UserAuthenticator userAuthenticator;
    private final UserFindPort userFindPort;
    private final IdentityProviderPort identityProviderPort;
    private final UserPasswordValidator userPasswordValidator;

    public void changePassword(String userId, String currentPassword, String newPassword) {
        log.info("Iniciando processo de alteração de senha para userId={}", userId);

        // 1. Buscar usuário
        User user = userFindPort.findByKeycloakId(userId)
                .orElseThrow(() -> new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuario nao encontrado", userId));

        // 2. Validar senha atual via autenticação
        userAuthenticator.authenticate(user.getEmail(), currentPassword);

        // 3. Validar regras de troca de senha
        userPasswordValidator.validatePasswordChange(currentPassword, newPassword, user.getEmail());

        // 4. Definir nova senha
        identityProviderPort.setPermanentPassword(userId, newPassword);

        log.info("Senha alterada com sucesso para userId={}", userId);
    }
}
