package com.safralogic.backend.modules.farm.domain.port;

import com.safralogic.backend.modules.farm.domain.entity.Farm;

/**
 * PORT DE ESCRITA: Define o contrato para salvar uma fazenda (nova ou
 * atualizada).
 * Implementado por
 * {@link com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmPersistenceAdapter}.
 */
public interface FarmSavePort {

    /**
     * Salva ou atualiza uma fazenda no banco de dados.
     *
     * @param farm entidade de domínio
     * @return fazenda salva com ID gerado
     */
    Farm save(Farm farm);
}
