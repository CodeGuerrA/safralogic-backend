package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserReactivationService {

    private final UserFindPort userFindPort;

    public User findForReactivation(String userId) {
        log.info("Buscando usuário (incluindo inativos) para reativação: userId={}", userId);

        User user = userFindPort.findByIdIncludingInactive(userId)
                .orElseThrow(() -> {
                    log.warn("Usuário não encontrado para reativação: userId={}", userId);
                    return new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuário não encontrado para reativação: " + userId, userId);
                });

        log.info("Usuário encontrado para reativação: userId={}, username={}", userId, user.getUsername());
        return user;
    }
}
