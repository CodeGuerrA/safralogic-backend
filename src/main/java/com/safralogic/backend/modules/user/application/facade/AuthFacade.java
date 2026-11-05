package com.safralogic.backend.modules.user.application.facade;

import com.safralogic.backend.modules.user.domain.dto.AuthLoginResult;
import com.safralogic.backend.modules.user.domain.dto.AuthTokenResult;

/**
 * Interface da Facade para operações de autenticação.
 * Define o contrato das operações de login e refresh token.
 */
public interface AuthFacade {

    /**
     * Realiza a autenticação do usuário.
     *
     * @param username nome de usuário
     * @param password senha
     * @param offlineAccess quando true, solicita sessão offline de longa duração (app mobile)
     * @return resultado do login (tokens ou indicação de troca de senha obrigatória)
     */
    AuthLoginResult login(String username, String password, boolean offlineAccess);

    /**
     * Atualiza o token de acesso.
     *
     * @param refreshToken token de atualização
     * @return novos tokens
     */
    AuthTokenResult refreshToken(String refreshToken);

    /**
     * Solicita a recuperação de senha para o email informado.
     * Gera um código de recuperação.
     *
     * @param email email do usuário
     */
    void requestPasswordRecovery(String email);

    /**
     * Redefine a senha do usuário mediante código de recuperação válido.
     *
     * @param email       email do usuário
     * @param code        código de recuperação
     * @param newPassword nova senha
     */
    void resetPassword(String email, String code, String newPassword);

    /**
     * Realiza o logout invalidando o refresh token.
     *
     * @param refreshToken token de atualização a ser invalidado
     */
    void logout(String refreshToken);
}
