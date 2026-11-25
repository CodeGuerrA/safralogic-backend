package com.safralogic.backend.modules.field.domain.port;

import java.util.List;

/**
 * Papel de quem filtra a própria consulta pelo dono do talhão: o dono é o da fazenda, que mora em outro
 * módulo, então a operação, a safra e a visita pedem aqui os ids dos talhões do usuário.
 */
public interface OwnedFieldIdsReader {

    /** Ids dos talhões ativos do usuário. */
    List<Long> findOwnedFieldIds(String userId);
}
