package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.application.exception.UserNotFoundException;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.persistence.UserFindPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserFinderService {

    private final UserFindPort userFindPort;

    public User findById(String id) {
        log.debug("Buscando usuario por id={}", id);
        return userFindPort.findByKeycloakId(id)
                .orElseThrow(() -> {
                    log.warn("Usuario nao encontrado: id={}", id);
                    return new UserNotFoundException(UserErrorCode.USER_NOT_FOUND, "Usuário não encontrado com ID: " + id, String.valueOf(id));
                });
    }

}
