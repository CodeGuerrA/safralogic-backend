package com.safralogic.backend.modules.farm.domain.port;

import java.util.Collection;
import java.util.List;

import com.safralogic.backend.modules.farm.domain.dto.response.FarmContext;

/**
 * Papel de quem lê fazendas ativas com o dono e o produtor, em lote, sem passar pelo repositório do módulo
 * (o talhão monta o contexto, a operação monta o resumo).
 */
public interface FarmContextReader {

    /** As fazendas ativas dos ids dados; id de fazenda inativa ou inexistente não volta. */
    List<FarmContext> findByIds(Collection<Long> ids);

    /** Todas as fazendas ativas do usuário. */
    List<FarmContext> findByOwner(String userId);
}
