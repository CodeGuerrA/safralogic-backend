package com.safralogic.backend.modules.user.application.service.auth;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.port.auth.AuthPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service responsável pela atualização do token de acesso.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserTokenRefresher {

    private final AuthPort authPort;

    public AuthTokenResult refresh(String refreshToken) {
        log.info("Executando serviço de atualização de token");
        return authPort.refreshToken(refreshToken);
    }
}
