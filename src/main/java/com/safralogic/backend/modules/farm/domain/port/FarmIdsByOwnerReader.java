package com.safralogic.backend.modules.farm.domain.port;

import java.util.List;

/** Papel de quem só precisa dos ids das fazendas ativas de um usuário, para filtrar a consulta do próprio módulo por dono. */
public interface FarmIdsByOwnerReader {

    List<Long> findIdsByOwner(String userId);
}
