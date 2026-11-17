package com.safralogic.backend.modules.field.domain.port;

import java.util.List;

/** Port de Saída: ids dos talhões do usuário que casam com um texto, para quem busca por nome de fora do módulo. */
public interface FieldIdSearchPort {

    List<Long> findIdsByOwnerAndIdentification(String userId, String term);
}
