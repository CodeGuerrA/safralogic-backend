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

    private Long visitWithPhotos(String photosJson) {
        return repository.save(VisitJpaEntity.builder()
                .fieldId(7L).cycleId(5L).title("Visita").date(LocalDate.of(2026, 3, 21))
                .startTime(LocalTime.NOON).userId("dono").status(VisitStatus.OPEN)
                .photos(photosJson).build()).getId();
    }

    @Test
    void findAllWithPhoto_keyStoredAsKeyOrLegacyUrl_findsBothByTheWholeKey() {
        Long current = visitWithPhotos("[\"fotos/21-03-2026-1.jpg\"]");
        Long legacy = visitWithPhotos("[\"http://minio:9000/safralogic/fotos/21-03-2026-1.jpg\"]");
        visitWithPhotos("[\"fotos/21-03-2026-11.jpg\"]");

        List<Visit> found = adapter.findAllWithPhoto("fotos/21-03-2026-1.jpg");

        assertThat(found).extracting(Visit::getId).containsExactlyInAnyOrder(current, legacy);
        // A visita chega ao domínio só com a chave: da URL inteira fica o último trecho (ObjectKeyUtils).
        assertThat(found).filteredOn(visit -> visit.getId().equals(legacy)).singleElement()
                .satisfies(visit -> assertThat(visit.getPhotos()).containsExactly("21-03-2026-1.jpg"));
    }

    @Test
    void findAllWithPhoto_wildcardCharactersInTheKey_treatsThemAsLiteral() {
        visitWithPhotos("[\"fotos/21-03-2026-1.jpg\"]");

        assertThat(adapter.findAllWithPhoto("fotos/21-03-2026-_.jpg")).isEmpty();
        assertThat(adapter.findAllWithPhoto("fotos/%.jpg")).isEmpty();
    }
}
