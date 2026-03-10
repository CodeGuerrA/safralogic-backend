package com.safralogic.backend.modules.producer.domain.port;

import java.util.List;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/**
 * Port de escrita para produtores.
 * Abstrai a persistência do domínio, evitando acoplamento direto com JPA.
 */
public interface ProducerSavePort {
    /** Persiste ou atualiza um único produtor. */
    Producer save(Producer producer);

    /**
     * Persiste uma lista de produtores em batch.
     * Utilizado na cascata de soft delete para evitar N queries individuais.
     *
     * @param producers lista de produtores a serem persistidos
     */
    List<Producer> saveAll(List<Producer> producers);
}
