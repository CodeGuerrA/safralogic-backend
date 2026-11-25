package com.safralogic.backend.modules.field.domain.port;

/**
 * Papel de quem confere o dono de um talhão sem juntar tabelas: o dono do talhão é o da fazenda, que mora em
 * outro módulo, então a operação pergunta aqui.
 */
public interface FieldOwnershipReader {

    /** O talhão está ativo e é do usuário? Talhão de outra pessoa e talhão que não existe dão o mesmo "não". */
    boolean isFieldOwnedBy(Long fieldId, String userId);
}
