package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserBusinessException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserDeletionService {

    private final UserFindPort userFindPort;

    public User findForDeletion(String userId) {
        log.info("Buscando usuário para deleção: userId={}", userId);

        User user = userFindPort.findByKeycloakId(userId)
                .orElseThrow(() -> new UserBusinessException(
                        UserErrorCode.USER_NOT_FOUND,
                        "Usuário não encontrado para deleção",
                        userId));

        log.info("Usuário encontrado para deleção: userId={}, username={}", userId, user.getUsername());
        return user;
    }
}
