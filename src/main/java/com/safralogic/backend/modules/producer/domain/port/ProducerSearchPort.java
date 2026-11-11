package com.safralogic.backend.modules.producer.domain.port;

import java.util.List;

import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

/**
 * PORT DE BUSCA: Define o contrato para pesquisa de produtores pelo nome (o
 * documento é guardado como hash e não entra na busca).
 * Implementado pela camada de infraestrutura (ProducerQueryAdapter).
 */
public interface ProducerSearchPort {

    PageResult<Producer> search(String userId, String query, PageQuery pageQuery);

    List<Producer> findByName(String userId, String name);
}
