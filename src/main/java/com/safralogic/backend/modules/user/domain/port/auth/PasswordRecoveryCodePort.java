package com.safralogic.backend.modules.user.domain.port.auth;

import java.time.Duration;

public interface PasswordRecoveryCodePort {
    void save(String email, String code, Duration ttl);

    String get(String email);

    /**
     * Conta mais uma tentativa de validação do e-mail e devolve o total. A contagem é
     * atômica e vale por e-mail numa janela fixa: código novo NÃO a zera, para pedir
     * código de novo não render tentativas novas a quem adivinha.
     */
    int incrementAttempts(String email);

    /** Zera as tentativas do e-mail; só o acerto do código deve chamar. */
    void clearAttempts(String email);

    /** Remove só o código; o contador de tentativas segue até a janela acabar. */
    void delete(String email);
}
