package com.safralogic.backend.modules.user.application.facade;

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
     * @return resultado da autenticação
     */
    AuthTokenResult login(String username, String password);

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

    /**
     * Busca o ID do usuário no Keycloak pelo username.
     *
     * @param username nome de usuário
     * @return ID do usuário no Keycloak
     */
    String findUserIdByUsername(String username);
}
