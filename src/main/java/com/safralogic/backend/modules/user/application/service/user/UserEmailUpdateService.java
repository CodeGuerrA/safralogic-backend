package com.safralogic.backend.modules.user.application.service.user;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.port.persistence.UserUpdateEmailPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserEmailUpdateService {

    private final UserUpdateEmailPort userUpdateEmailPort;
    private final UserFinderService userFinder;

    public User updateEmail(String userId, String newEmail) {
        log.info("Atualizando email do usuário: userId={}", userId);
        userUpdateEmailPort.updateEmail(userId, newEmail);
        return userFinder.findById(userId);
    }
}
