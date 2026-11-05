package com.safralogic.backend.modules.sync.infrastructure.loader;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Montagem comum dos loaders: id para resposta. Os loaders reaproveitam repositório e mapeadores do próprio
 * módulo dono da tabela, para o item ser byte a byte o DTO que a rota atual devolve. O sync é a única
 * leitura que atravessa os módulos desta forma; a decisão de posse fica no feed (consulta nativa), não aqui.
 */
final class SyncLoaderSupport {

    private SyncLoaderSupport() {
    }

    static <E> Map<Long, Object> byId(Collection<E> rows, Function<E, Long> idOf, Function<E, Object> toResponse) {
        Map<Long, Object> result = new LinkedHashMap<>();
        for (E row : rows) {
            result.put(idOf.apply(row), toResponse.apply(row));
        }
        return result;
    }
}
