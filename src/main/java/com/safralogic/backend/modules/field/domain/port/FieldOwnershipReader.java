package com.safralogic.backend.modules.field.domain.port;

import java.util.List;

/**
 * Papel de quem confere o dono de talhões sem juntar tabelas: o dono do talhão é o da fazenda, que mora em
 * outro módulo, então a operação, a safra e a visita perguntam aqui.
 */
public interface FieldOwnershipReader {

    /** Ids dos talhões ativos do usuário, para filtrar a própria consulta por dono. */
    List<Long> findOwnedFieldIds(String userId);

    /** O talhão está ativo e é do usuário? Talhão de outra pessoa e talhão que não existe dão o mesmo "não". */
    boolean isFieldOwnedBy(Long fieldId, String userId);
}
