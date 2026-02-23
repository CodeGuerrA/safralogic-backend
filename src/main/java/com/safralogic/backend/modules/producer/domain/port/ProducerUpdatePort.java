package com.safralogic.backend.modules.producer.domain.port;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * PORT DE ATUALIZAÇÃO: Define o contrato para atualizar dados de um produtor existente.
 * Implementado pela camada de infraestrutura (ProducerPersistenceAdapter).
 */
public interface ProducerUpdatePort {

    /**
     * Persiste as alterações de um produtor já existente no banco.
     */
    Producer update(Producer producer);
}
