package com.safralogic.backend.modules.agrilibrary.domain.port;

import java.util.List;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

/**
 * Port de escrita para a Biblioteca Agrícola.
 * Abstrai a persistência do domínio, evitando acoplamento direto com JPA.
 */
public interface SaveAgriLibraryPort {
    /** Persiste ou atualiza um único item da biblioteca. */
    AgriculturalLibrary save(AgriculturalLibrary entity);

    /**
     * Persiste uma lista de itens em batch.
     * Utilizado na cascata de soft delete para evitar N queries individuais.
     *
     * @param entities lista de itens a serem persistidos
     */
    List<AgriculturalLibrary> saveAll(List<AgriculturalLibrary> entities);
}
