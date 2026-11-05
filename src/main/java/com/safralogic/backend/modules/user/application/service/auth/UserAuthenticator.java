package com.safralogic.backend.modules.user.application.service.auth;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;
import com.safralogic.backend.modules.user.domain.port.auth.AuthPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service responsável pela autenticação do usuário.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthenticator {

    private final AuthPort authPort;

    /**
     * Autentica com sessão normal (verificação de senha atual, troca de senha).
     */
    public AuthTokenResult authenticate(String username, String password) {
        return authenticate(username, password, false);
    }

    public AuthTokenResult authenticate(String username, String password, boolean offlineAccess) {
        log.info("Executando serviço de autenticação");
        return authPort.authenticate(username, password, offlineAccess);
    }
}
