package com.safralogic.backend.modules.user.domain.port.auth;

import java.time.Duration;

public interface PasswordRecoveryCodePort {
    void save(String email, String code, Duration ttl);

    String get(String email);

    /**
     * Conta mais uma tentativa de validação do código atual do e-mail e devolve o
     * total. A contagem é atômica (vale sob requisições simultâneas), expira junto
     * com o código e recomeça quando um código novo é salvo.
     */
    int incrementAttempts(String email);

    void delete(String email);
}
