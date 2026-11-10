package com.safralogic.backend.modules.user.domain.port.identity;

import java.util.List;

import com.safralogic.backend.modules.user.domain.enums.UserRole;

/**
 * Port para operacoes de atribuicao de roles no provedor de identidade.
 * Define o contrato para gerenciamento de roles de usuarios.
 */
public interface UserRoleAssignmentPort {

    /**
     * Atribui uma role a um usuario no provedor de identidade.
     *
     * @param keycloakUserId ID do usuario no provedor de identidade
     * @param role role a ser atribuida
     */
    void assignRole(String keycloakUserId, UserRole role);

    /**
     * Remove uma role de um usuario no provedor de identidade.
     *
     * @param keycloakUserId ID do usuario no provedor de identidade
     * @param role role a ser removida
     */
    void removeRole(String keycloakUserId, UserRole role);

    /**
     * Consulta as roles atuais de um usuario no provedor de identidade.
     *
     * @param keycloakUserId ID do usuario no provedor de identidade
     * @return lista com os nomes das roles atribuidas ao usuario
     */
    List<String> getUserRoles(String keycloakUserId);

    /**
     * Remove as roles de sistema (UserRole) de um usuario no provedor de identidade. As roles padrao do
     * provedor, como offline_access, nao sao tocadas.
     *
     * @param keycloakUserId ID do usuario no provedor de identidade
     */
    void removeAllRoles(String keycloakUserId);
}
