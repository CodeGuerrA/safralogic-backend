package com.safralogic.backend.modules.user.domain.port.auth;

import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;

/**
 * Port para operações de autenticação.
 * Define o contrato que deve ser implementado pela camada de infraestrutura.
 */
public interface AuthPort {

    /**
     * Autentica um usuário com username e senha.
     *
     * @param username nome de usuário
     * @param password senha
     * @param offlineAccess quando true, solicita refresh token offline (sessão longa, sem sinal)
     * @return resultado da autenticação
     */
    AuthTokenResult authenticate(String username, String password, boolean offlineAccess);

    /**
     * Atualiza o token de acesso usando um refresh token.
     *
     * @param refreshToken token de atualização
     * @return resultado da renovação
     */
    AuthTokenResult refreshToken(String refreshToken);

    /**
     * Realiza o logout invalidando o refresh token.
     *
     * @param refreshToken token de atualização a ser invalidado
     */
    void logout(String refreshToken);
}
