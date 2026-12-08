package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import java.util.List;

/**
 * Resposta das buscas de operações de um talhão: as operações ou, quando o talhão não foi identificado, o aviso do que
 * fazer (os talhões já foram mostrados em botões). Sem o aviso, a lista vazia seria lida como "o talhão não tem
 * operação".
 */
public record OperationSearchResult<T>(String note, List<T> operations) {

    public static <T> OperationSearchResult<T> of(List<T> operations) {
        return new OperationSearchResult<>(null, operations);
    }

    public static <T> OperationSearchResult<T> note(String note) {
        return new OperationSearchResult<>(note, List.of());
    }
}
