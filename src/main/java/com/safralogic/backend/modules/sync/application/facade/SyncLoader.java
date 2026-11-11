package com.safralogic.backend.modules.sync.application.facade;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;
import com.safralogic.backend.modules.sync.domain.port.SyncItemLoader;

/**
 * Loader genérico: lê as linhas pelos ids e devolve id para resposta. Cada módulo monta o seu, com o
 * próprio repositório e os próprios mapeadores, e o registra como bean; o sync só conhece a porta
 * {@link SyncItemLoader}. A decisão de posse fica no feed (consulta nativa), não aqui. A leitura e a
 * conversão rodam na mesma transação somente leitura, para o mapeamento enxergar associações preguiçosas.
 */
@Transactional(readOnly = true)
public class SyncLoader<E> implements SyncItemLoader {

    private final SyncEntity entity;
    private final Function<Collection<Long>, List<E>> reader;
    private final Function<E, Long> idOf;
    private final Function<E, Object> toResponse;

    public SyncLoader(SyncEntity entity, Function<Collection<Long>, List<E>> reader, Function<E, Long> idOf,
            Function<E, Object> toResponse) {
        this.entity = entity;
        this.reader = reader;
        this.idOf = idOf;
        this.toResponse = toResponse;
    }

    @Override
    public SyncEntity entity() {
        return entity;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        Map<Long, Object> result = new LinkedHashMap<>();
        for (E row : reader.apply(ids)) {
            result.put(idOf.apply(row), toResponse.apply(row));
        }
        return result;
    }
}
