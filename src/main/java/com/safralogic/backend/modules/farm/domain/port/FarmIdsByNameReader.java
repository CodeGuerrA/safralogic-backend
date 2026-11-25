package com.safralogic.backend.modules.farm.domain.port;

import java.util.List;

/** Papel de quem só precisa dos ids das fazendas ativas do usuário que têm este nome (busca de talhões pelo nome da fazenda). */
public interface FarmIdsByNameReader {

    List<Long> findIdsByName(String name, String userId);
}
