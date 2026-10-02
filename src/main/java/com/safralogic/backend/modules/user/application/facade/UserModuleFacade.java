package com.safralogic.backend.modules.user.application.facade;

import com.safralogic.backend.modules.user.domain.dto.CreateUserDomainRequest;
import com.safralogic.backend.modules.user.domain.entity.User;
import com.safralogic.backend.modules.user.domain.enums.UserRole;

/**
 * Interface da Facade principal para o módulo de Usuário.
 * Define o contrato de operações da camada de Aplicação disponíveis para a
 * camada de API.
 */
public interface UserModuleFacade {

    /**
     * Cria um novo usuário, coordenando a validação, criação da entidade e
     * persistência.
     *
     * @param request dados para criação
     * @return Usuário criado e salvo
     */
    User createUser(CreateUserDomainRequest request);

    /**
     * Deleta um usuário existente, coordenando a remoção no provedor de identidade
     * e no banco de dados.
     *
     * @param userId ID do usuário a ser deletado
     */
    void deleteUser(String userId);

    /**
     * Reativa um usuário que estava inativo, coordenando a reativação no
     * banco de dados e no provedor de identidade.
     *
     * @param userId ID do usuário a ser reativado
     */
    void reactivateUser(String userId);

    /**
     * Atualiza o email de um usuário existente, coordenando a atualização no
     * provedor de identidade e no banco de dados.
     *
     * @param userId ID do usuário a ser atualizado
     * @param email  novo email
     * @return Usuário atualizado
     */
    User updateUserEmail(String userId, String email);

    /**
     * Primeiro acesso: troca a senha temporária pela permanente, com a senha
     * temporária como prova de posse da conta.
     *
     * @param userId            ID do usuário
     * @param temporaryPassword senha temporária recebida na criação
     * @param newPassword       nova senha permanente
     */
    void setFirstAccessPassword(String userId, String temporaryPassword, String newPassword);

    /**
     * Atribui uma role a um usuario existente.
     *
     * @param userId ID do usuario (keycloakId)
     * @param role   role a ser atribuida
     */
    void assignRole(String userId, UserRole role);

    /**
     * Remove uma role de um usuario existente.
     *
     * @param userId ID do usuario (keycloakId)
     * @param role   role a ser removida
     */
    void removeRole(String userId, UserRole role);

    /**
     * Define uma senha inicial para um usuário existente.
     *
     * @param username    username do usuário
     * @param newPassword nova senha permanente
     */
    void setInitialPassword(String username, String newPassword);

    /**
     * Altera a senha do usuário, validando a senha atual.
     *
     * @param userId          ID do usuário (keycloakId)
     * @param currentPassword Senha atual
     * @param newPassword     Nova senha
     */
    void changePassword(String userId, String currentPassword, String newPassword);
}
