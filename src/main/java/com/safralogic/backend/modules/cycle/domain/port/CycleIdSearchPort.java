package com.safralogic.backend.modules.cycle.domain.port;

import java.util.List;

/** Port de Saída: ids das safras do usuário que casam com um texto, para quem busca por nome de fora do módulo. */
public interface CycleIdSearchPort {

    List<Long> findIdsByOwnerAndName(String userId, String term);
}
