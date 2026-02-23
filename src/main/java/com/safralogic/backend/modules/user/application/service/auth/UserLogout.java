package com.safralogic.backend.modules.user.application.service.auth;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.user.domain.port.auth.AuthPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Service responsável por realizar o logout do usuário,
 * delegando a invalidação do refresh token para o AuthPort.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserLogout {

    private final AuthPort authPort;

    /**
     * Realiza o logout invalidando o refresh token.
     *
     * @param refreshToken token de atualização a ser invalidado
     */
    public void logout(String refreshToken) {
        log.info("Executando serviço de logout");
        authPort.logout(refreshToken);
    }
}
