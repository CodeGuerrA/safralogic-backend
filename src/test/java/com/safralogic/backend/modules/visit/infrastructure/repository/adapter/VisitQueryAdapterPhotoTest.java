package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitStatus;
import com.safralogic.backend.modules.visit.infrastructure.repository.VisitRepository;
import com.safralogic.backend.modules.visit.infrastructure.repository.entity.VisitJpaEntity;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitDiagnosticItemPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitPersistenceMapperImpl;

/**
 * A foto é conferida pela chave (SEC-02): a busca no banco precisa achar a chave
 * como texto literal — "_" e "%" não viram curinga — e como item inteiro da
 * lista, não como pedaço de outra chave.
 */
@DataJpaTest
@Import({ VisitQueryAdapter.class, VisitPersistenceMapperImpl.class, VisitDiagnosticItemPersistenceMapperImpl.class,
        AgriculturalLibraryPersistenceMapperImpl.class })
class VisitQueryAdapterPhotoTest {

    @Autowired private VisitQueryAdapter adapter;
    @Autowired private VisitRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    private Long visitWithPhotos(String fotosJson) {
        return repository.save(VisitJpaEntity.builder()
                .fieldId(7L).cycleId(5L).title("Visita").date(LocalDate.of(2026, 3, 21))
                .horaInicio(LocalTime.NOON).usuarioId("dono").status(VisitStatus.OPEN)
                .fotos(fotosJson).build()).getId();
    }

    @Test
    void findsTheVisitByTheWholeKey_evenWhenStoredAsALegacyUrl() {
        Long current = visitWithPhotos("[\"fotos/21-03-2026-1.jpg\"]");
        Long legacy = visitWithPhotos("[\"http://minio:9000/safralogic/fotos/21-03-2026-1.jpg\"]");
        visitWithPhotos("[\"fotos/21-03-2026-11.jpg\"]");

        List<Long> found = adapter.findAllWithPhoto("fotos/21-03-2026-1.jpg").stream().map(Visit::getId).toList();

        assertThat(found).containsExactlyInAnyOrder(current, legacy);
    }

    @Test
    void wildcardCharacters_areLiteral() {
        visitWithPhotos("[\"fotos/21-03-2026-1.jpg\"]");

        assertThat(adapter.findAllWithPhoto("fotos/21-03-2026-_.jpg")).isEmpty();
        assertThat(adapter.findAllWithPhoto("fotos/%.jpg")).isEmpty();
    }
}
