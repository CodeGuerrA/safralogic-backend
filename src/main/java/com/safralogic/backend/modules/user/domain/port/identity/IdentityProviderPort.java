package com.safralogic.backend.modules.user.domain.port.identity;

import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationRequest;
import com.safralogic.backend.modules.user.domain.dto.IdentityProviderCreationResponse;

/**
 * Port para operações de gerenciamento de usuários no provedor de identidade.
 * Define o contrato que deve ser implementado pela camada de infraestrutura.
 */
public interface IdentityProviderPort {

    /**
     * Cria um novo usuário no provedor de identidade.
     *
     * @param request dados do usuário a ser criado
     * @return resposta contendo o ID do usuário criado e senha temporária
     */
    IdentityProviderCreationResponse createUser(IdentityProviderCreationRequest request);

    /**
     * Inativa um usuário do provedor de identidade.
     *
     * @param userId ID do usuário no provedor de identidade
     */
    void deactivateUser(String userId);

    /**
     * Reativa um usuário no provedor de identidade.
     *
     * @param userId ID do usuário no provedor de identidade
     */
    void reactivateUser(String userId);

    /**
     * Atualiza os dados do usuário no provedor de identidade.
     *
     * @param userId ID do usuário no provedor de identidade
     * @param email  novo email
     */
    void updateUser(String userId, String email);

    /**
     * Define uma senha permanente para o usuário e encerra todas as sessões dele,
     * inclusive as offline do app. Falha ao encerrar as sessões não desfaz a troca.
     *
     * @param userId      ID do usuário no provedor de identidade
     * @param newPassword nova senha permanente
     */
    void setPermanentPassword(String userId, String newPassword);

}
