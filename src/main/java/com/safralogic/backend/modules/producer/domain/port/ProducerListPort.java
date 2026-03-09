package com.safralogic.backend.modules.producer.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * PORT DE LEITURA: Define o contrato para listar produtores com paginação.
 * Implementado pela camada de infraestrutura (ProducerPersistenceAdapter).
 * Retorna apenas produtores ativos — o filtro é aplicado automaticamente
 * via @SQLRestriction na entidade JPA.
 */
public interface ProducerListPort {

    /**
     * Lista todos os produtores ativos com paginação.
     *
     * @param pageable parâmetros de paginação
     * @return página de produtores
     */
    Page<Producer> findAll(String userId, Pageable pageable);
}
