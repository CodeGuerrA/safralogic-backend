package com.safralogic.backend.modules.producer.domain.port;

import java.util.List;
import java.util.Optional;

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

    List<Producer> findByUserId(String userId);

}
