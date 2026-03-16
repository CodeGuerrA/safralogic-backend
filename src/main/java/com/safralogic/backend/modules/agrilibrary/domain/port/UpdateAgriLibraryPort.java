package com.safralogic.backend.modules.agrilibrary.domain.port;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;

/**
 * Port de atualização para a Biblioteca Agrícola.
 * Define o contrato para atualizar dados de um item existente.
 */
public interface UpdateAgriLibraryPort {
    /**
     * Persiste as alterações de um item da biblioteca existente no banco.
     *
     * @param entity entidade de domínio com os dados atualizados
     * @return item atualizado
     */
    AgriculturalLibrary update(AgriculturalLibrary entity);
}
