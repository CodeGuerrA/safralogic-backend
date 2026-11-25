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
 *
 * <p>Quem precisa de dado de outro módulo para montar a resposta (a visita pede o nome do item da biblioteca)
 * usa {@link #batched}: a conversão recebe a página inteira de linhas de uma vez e faz uma consulta só por
 * página, em vez de uma por linha.
 */
@Transactional(readOnly = true)
public class SyncLoader<E> implements SyncItemLoader {

    private final SyncEntity entity;
    private final Function<Collection<Long>, List<E>> reader;
    private final Function<E, Long> idOf;
    private final PageConverter<E> toResponses;

    public SyncLoader(SyncEntity entity, Function<Collection<Long>, List<E>> reader, Function<E, Long> idOf,
            Function<E, Object> toResponse) {
        this(entity, reader, idOf, (PageConverter<E>) rows -> rows.stream().map(toResponse).toList());
    }

    private SyncLoader(SyncEntity entity, Function<Collection<Long>, List<E>> reader, Function<E, Long> idOf,
            PageConverter<E> toResponses) {
        this.entity = entity;
        this.reader = reader;
        this.idOf = idOf;
        this.toResponses = toResponses;
    }

    /** Converte todas as linhas da página de uma vez e devolve as respostas na mesma ordem das linhas. */
    @FunctionalInterface
    public interface PageConverter<E> {
        List<Object> convert(List<E> rows);
    }

    /** Loader cuja conversão recebe todas as linhas da página: uma consulta ao outro módulo por página. */
    public static <E> SyncLoader<E> batched(SyncEntity entity, Function<Collection<Long>, List<E>> reader,
            Function<E, Long> idOf, PageConverter<E> toResponses) {
        return new SyncLoader<>(entity, reader, idOf, toResponses);
    }

    @Override
    public SyncEntity entity() {
        return entity;
    }

    @Override
    public Map<Long, Object> load(Collection<Long> ids) {
        List<E> rows = reader.apply(ids);
        List<Object> responses = toResponses.convert(rows);
        Map<Long, Object> result = new LinkedHashMap<>();
        for (int i = 0; i < rows.size(); i++) {
            result.put(idOf.apply(rows.get(i)), responses.get(i));
        }
        return result;
    }
}
