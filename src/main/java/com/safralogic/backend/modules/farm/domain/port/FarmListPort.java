package com.safralogic.backend.modules.farm.domain.port;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.farm.domain.entity.Farm;

/**
 * PORT DE LISTAGEM: Define o contrato para listar fazendas por produtor com
 * paginação.
 * Implementado por
 * {@link com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmQueryAdapter}.
 * Retorna apenas fazendas ativas — o filtro é aplicado via @SQLRestriction.
 */
public interface FarmListPort {

    /**
     * Lista todas as fazendas ativas de um produtor com paginação.
     *
     * @param producerId ID do produtor dono das fazendas
     * @param pageable   parâmetros de paginação
     * @return página de fazendas
     */
    Page<Farm> findAllByProducerId(Long producerId, String userId, Pageable pageable);
}
