package com.safralogic.backend.modules.producer.domain.port;

import java.util.List;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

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
     * @param pageQuery parâmetros de paginação
     * @return página de produtores
     */
    PageResult<Producer> findAll(String userId, PageQuery pageQuery);

    /**
     * Lista todos os produtores de um usuário (sem paginação), sem a quantidade de fazendas: serve a quem só
     * carrega os produtores para agir sobre eles.
     */
    List<Producer> findByUserId(String userId);

    /**
     * Lista todos os produtores de um usuário (sem paginação), retornando DTOs de
     * detalhe.
     */
    List<ProducerResponseDetails> findAllDetailsByUserId(String userId);
}
