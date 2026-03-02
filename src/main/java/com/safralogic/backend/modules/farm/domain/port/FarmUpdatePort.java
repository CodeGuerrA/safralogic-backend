package com.safralogic.backend.modules.farm.domain.port;

import com.safralogic.backend.modules.farm.domain.entity.Farm;

/**
 * PORT DE ATUALIZAÇÃO: Define o contrato para atualizar dados de uma fazenda
 * existente.
 * Implementado por
 * {@link com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmPersistenceAdapter}.
 */
public interface FarmUpdatePort {

    /**
     * Persiste as alterações de uma fazenda já existente no banco.
     *
     * @param farm entidade de domínio com os dados atualizados
     * @return fazenda atualizada
     */
    Farm update(Farm farm);
}
