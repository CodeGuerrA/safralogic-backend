package com.safralogic.backend.modules.farm.domain.port;

import java.util.List;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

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
     * @param pageQuery parâmetros de paginação
     * @return página de fazendas
     */
    PageResult<Farm> listAll(Long producerId, String userId, PageQuery pageQuery);

    List<FarmResponseDetails> findByUserId(String userId);
}
