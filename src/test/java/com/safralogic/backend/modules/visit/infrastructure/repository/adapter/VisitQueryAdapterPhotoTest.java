package com.safralogic.backend.modules.visit.infrastructure.repository.adapter;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.entity.FarmJpaEntity;
import com.safralogic.backend.modules.field.infrastructure.repository.entity.FieldJpaEntity;
import com.safralogic.backend.modules.producer.fixture.ProducerFixture;
import com.safralogic.backend.modules.producer.infrastructure.repository.entity.ProducerJpaEntity;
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
@Import({ CrossModulePortsTestConfig.class, VisitQueryAdapter.class, VisitPersistenceMapperImpl.class, VisitDiagnosticItemPersistenceMapperImpl.class,
        AgriculturalLibraryPersistenceMapperImpl.class })
class VisitQueryAdapterPhotoTest {

    @Autowired private VisitQueryAdapter adapter;
    @Autowired private VisitRepository repository;
    @Autowired private TestEntityManager em;

    private Long anaFieldId;
    private Long brunoFieldId;

    @BeforeEach
    void clean() {
        repository.deleteAll();
        anaFieldId = field("ana").getId();
        brunoFieldId = field("bruno").getId();
    }

    private FieldJpaEntity field(String userId) {
        ProducerJpaEntity producer = ProducerFixture.validJpaEntity();
        producer.setId(null);
        producer.setUserId(userId);
        producer.setEmail(userId + "@teste.com");
        producer.setDocument("doc-" + userId); // documento é único
        producer = em.persistAndFlush(producer);
        FarmJpaEntity farm = em.persistAndFlush(FarmJpaEntity.builder().name("Fazenda " + userId).city("C")
                .state("ST").producerId(producer.getId()).userId(userId).active(true).build());
        return em.persistAndFlush(FieldJpaEntity.builder().farmId(farm.getId()).identification("A1")
                .area(BigDecimal.TEN).soilType("S").active(true).build());
    }

    private Long visitWithPhotos(String photosJson) {
        return visitWithPhotos(anaFieldId, photosJson);
    }

    private Long visitWithPhotos(Long fieldId, String photosJson) {
        return repository.save(VisitJpaEntity.builder()
                .fieldId(fieldId).cycleId(5L).title("Visita").date(LocalDate.of(2026, 3, 21))
                .startTime(LocalTime.NOON).userId("dono").status(VisitStatus.OPEN)
                .photos(photosJson).build()).getId();
    }

    @Test
    void findAllWithPhoto_keyStoredAsKeyOrLegacyUrl_findsBothByTheWholeKey() {
        Long current = visitWithPhotos("[\"fotos/21-03-2026-1.jpg\"]");
        Long legacy = visitWithPhotos("[\"http://minio:9000/safralogic/fotos/21-03-2026-1.jpg\"]");
        visitWithPhotos("[\"fotos/21-03-2026-11.jpg\"]");

        List<Visit> found = adapter.findAllWithPhoto("fotos/21-03-2026-1.jpg", "ana");

        assertThat(found).extracting(Visit::getId).containsExactlyInAnyOrder(current, legacy);
        // A visita chega ao domínio só com a chave: da URL inteira fica o último trecho (ObjectKeyUtils).
        assertThat(found).filteredOn(visit -> visit.getId().equals(legacy)).singleElement()
                .satisfies(visit -> assertThat(visit.getPhotos()).containsExactly("21-03-2026-1.jpg"));
    }

    @Test
    void findAllWithPhoto_wildcardCharactersInTheKey_treatsThemAsLiteral() {
        visitWithPhotos("[\"fotos/21-03-2026-1.jpg\"]");

        assertThat(adapter.findAllWithPhoto("fotos/21-03-2026-_.jpg", "ana")).isEmpty();
        assertThat(adapter.findAllWithPhoto("fotos/%.jpg", "ana")).isEmpty();
    }

    /* Chave curta como "g" casa com muita coisa: a busca nunca pode sair das visitas do usuário. */
    @Test
    void findAllWithPhoto_onlyLooksAtVisitsOfFieldsOwnedByTheUser() {
        Long ana = visitWithPhotos(anaFieldId, "[\"fotos-21-03-2026-g\"]");
        visitWithPhotos(brunoFieldId, "[\"fotos-21-03-2026-g\"]");

        assertThat(adapter.findAllWithPhoto("fotos-21-03-2026-g", "ana")).extracting(Visit::getId)
                .containsExactly(ana);
        assertThat(adapter.findAllWithPhoto("fotos-21-03-2026-g", "carla")).isEmpty();
    }
}
