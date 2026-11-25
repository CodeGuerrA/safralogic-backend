package com.safralogic.backend.modules.sync.application.facade;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/**
 * O loader em lote entrega a página inteira de linhas à conversão de uma vez: é o que permite à visita pedir os
 * nomes da biblioteca em uma consulta por página do feed, no lugar de uma por visita.
 */
class SyncLoaderBatchTest {

    private record Row(long id, String name) {
    }

    @Test
    void batchedLoader_convertsThePageInOneCall_keepingTheOrderOfTheRows() {
        List<List<Row>> pagesSeenByTheConverter = new ArrayList<>();
        SyncLoader<Row> loader = SyncLoader.batched(SyncEntity.VISIT, this::threeRows, Row::id, rows -> {
            pagesSeenByTheConverter.add(rows);
            return rows.stream().<Object>map(row -> "visita " + row.name()).toList();
        });

        Map<Long, Object> loaded = loader.load(List.of(1L, 2L, 3L));

        assertThat(pagesSeenByTheConverter).hasSize(1);
        assertThat(pagesSeenByTheConverter.get(0)).hasSize(3);
        assertThat(loaded).containsExactly(Map.entry(1L, "visita a"), Map.entry(2L, "visita b"), Map.entry(3L, "visita c"));
    }

    @Test
    void rowByRowLoader_keepsWorkingAsBefore() {
        SyncLoader<Row> loader = new SyncLoader<>(SyncEntity.VISIT, this::threeRows, Row::id, row -> row.name().toUpperCase());

        assertThat(loader.load(List.of(1L, 2L, 3L))).containsExactly(Map.entry(1L, "A"), Map.entry(2L, "B"), Map.entry(3L, "C"));
    }

    private List<Row> threeRows(Collection<Long> ids) {
        return List.of(new Row(1, "a"), new Row(2, "b"), new Row(3, "c"));
    }
}
