package com.safralogic.backend.modules.producer.domain.port;

import java.util.Optional;
import java.util.UUID;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * PORT DE LEITURA: Define o contrato para buscar produtores no banco de dados.
 * Implementado pela camada de infraestrutura (ProducerPersistenceAdapter).
 * Retorna apenas produtores ativos — o filtro é aplicado automaticamente
 * via @SQLRestriction na entidade JPA.
 */
public interface ProducerFindPort {

    /**
     * Busca um produtor pelo ID.
     * Retorna vazio se o produtor não existir ou estiver inativo (soft delete).
     */
    Optional<Producer> findById(Long id, String userId);

    /** Como {@link #findById}, mas com a quantidade de fazendas preenchida: só para quem devolve o produtor na resposta. */
    Optional<Producer> findByIdWithFarmCount(Long id, String userId);

    /** Reenvio do app: o produtor que ESTE usuário criou com este clientRequestId (nunca só pelo UUID). */
    Optional<Producer> findByUserIdAndClientRequestId(String userId, UUID clientRequestId);

}
