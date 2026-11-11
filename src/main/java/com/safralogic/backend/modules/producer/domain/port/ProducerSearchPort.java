package com.safralogic.backend.modules.producer.domain.port;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * PORT DE BUSCA: Define o contrato para pesquisa de produtores pelo nome (o
 * documento é guardado como hash e não entra na busca).
 * Implementado pela camada de infraestrutura (ProducerQueryAdapter).
 */
public interface ProducerSearchPort {

    Page<Producer> search(String userId, String query, Pageable pageable);

    List<Producer> findByName(String userId, String name);
}
