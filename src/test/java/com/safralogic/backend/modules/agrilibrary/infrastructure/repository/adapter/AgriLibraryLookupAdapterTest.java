package com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.agrilibrary.domain.dto.response.AgriLibraryRef;
import com.safralogic.backend.modules.agrilibrary.domain.enums.AgriculturalLibraryType;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.entity.AgriculturalLibraryJpaEntity;

/** A leitura em lote que a visita usa para pôr nome e tipo nos itens diagnósticos: o contrato é o record, não a entidade. */
@DataJpaTest
@Import(AgriLibraryLookupAdapter.class)
class AgriLibraryLookupAdapterTest {

    @Autowired private AgriLibraryLookupAdapter adapter;
    @Autowired private TestEntityManager em;

    @Test
    void returnsNameAndTypeOfTheActiveItemsOfTheIds_inOneCall() {
        Long rust = em.persistAndFlush(item("Ferrugem", AgriculturalLibraryType.DISEASE, true)).getId();
        Long caterpillar = em.persistAndFlush(item("Lagarta", AgriculturalLibraryType.PEST, true)).getId();
        em.persistAndFlush(item("Excluída", AgriculturalLibraryType.PEST, false));

        List<AgriLibraryRef> refs = adapter.findAllByIds(List.of(rust, caterpillar, 987_654L));

        assertThat(refs).extracting(AgriLibraryRef::id, AgriLibraryRef::name, AgriLibraryRef::type)
                .containsExactlyInAnyOrder(tuple(rust, "Ferrugem", "DISEASE"),
                        tuple(caterpillar, "Lagarta", "PEST"));
    }

    @Test
    void anInactiveItemDoesNotComeBack_andNoIdsMeansNoQuery() {
        Long deleted = em.persistAndFlush(item("Excluída", AgriculturalLibraryType.PEST, false)).getId();
        em.clear();

        assertThat(adapter.findAllByIds(List.of(deleted))).isEmpty();
        assertThat(adapter.findAllByIds(List.of())).isEmpty();
    }

    private static AgriculturalLibraryJpaEntity item(String name, AgriculturalLibraryType type, boolean active) {
        AgriculturalLibraryJpaEntity entity = new AgriculturalLibraryJpaEntity();
        entity.setName(name);
        entity.setType(type);
        entity.setUserId("ana");
        entity.setActive(active);
        return entity;
    }
}
