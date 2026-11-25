package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.shared.pagination.PageQuery;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;

/**
 * A janela do alerta da EXT-10 sai do banco, não da memória: sobrevive a reinício e
 * deploy. Uma extração é divergente quando alguma camada ficou DIVERGENT ou
 * OUT_OF_RANGE; só contam as lidas (EXTRACTED) do mesmo laboratório, da mais nova
 * para a mais antiga.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:extraction-quality;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisPersistenceAdapter.class, SoilAnalysisPersistenceMapperImpl.class })
class ExtractionQualityQueryTest {

    private static final LocalDateTime BASE = LocalDateTime.of(2026, 9, 1, 8, 0);

    @MockitoBean private SyncDeletionRecorder syncDeletions; // a lápide tem teste próprio, no Postgres
    @Autowired private SoilAnalysisPersistenceAdapter adapter;
    @Autowired private SoilAnalysisRepository analysisRepository;
    @Autowired private SoilAnalysisLayerRepository layerRepository;

    @AfterEach
    void clean() {
        layerRepository.deleteAll();
        analysisRepository.deleteAll();
    }

    private void extraction(String lab, ExtractionStatus status, int minutes, ConsistencyStatus... layers) {
        Long id = analysisRepository.save(SoilAnalysisJpaEntity.builder()
                .fieldId(1L).fileName("laudo.pdf").objectKey("k-" + System.nanoTime())
                .labName(lab).extractionStatus(status).extractedAt(BASE.plusMinutes(minutes)).build()).getId();
        for (int i = 0; i < layers.length; i++) {
            layerRepository.save(SoilAnalysisLayerJpaEntity.builder()
                    .soilAnalysisId(id).rowIndex(i).consistencyStatus(layers[i]).build());
        }
    }

    @Test
    void recentDivergence_newestFirst_onlyThisLabAndOnlyExtracted() {
        extraction("Lab X", ExtractionStatus.EXTRACTED, 1, ConsistencyStatus.OK, ConsistencyStatus.DIVERGENT);
        extraction("Lab X", ExtractionStatus.EXTRACTED, 2, ConsistencyStatus.OK, ConsistencyStatus.NOT_POSSIBLE);
        extraction("Lab X", ExtractionStatus.EXTRACTED, 3, ConsistencyStatus.OUT_OF_RANGE);
        extraction("Lab X", ExtractionStatus.FAILED, 4);
        extraction("Lab Y", ExtractionStatus.EXTRACTED, 5, ConsistencyStatus.DIVERGENT);

        assertThat(adapter.recentDivergence("Lab X", 20)).containsExactly(true, false, true);
    }

    @Test
    void recentDivergence_respectsTheLimit() {
        for (int i = 0; i < 5; i++) {
            extraction("Lab X", ExtractionStatus.EXTRACTED, i, ConsistencyStatus.OK);
        }

        assertThat(adapter.recentDivergence("Lab X", 3)).hasSize(3);
    }

    @Test
    void unknownLab_hasNoWindow() {
        assertThat(adapter.recentDivergence(null, 20)).isEqualTo(List.of());
    }

    /* EXT-09: o talhão vê os laudos do ciclo dele e os de outro talhão com amostra ligada a ele. */
    @Test
    void listByCycleOrLinkedField_includesReportsWithASampleLinkedToTheField() {
        Long doCiclo = analysisRepository.save(SoilAnalysisJpaEntity.builder().fieldId(2L).cycleId(20L)
                .fileName("a.pdf").objectKey("k-a-" + System.nanoTime()).build()).getId();
        Long ligado = analysisRepository.save(SoilAnalysisJpaEntity.builder().fieldId(1L).cycleId(10L)
                .fileName("b.pdf").objectKey("k-b-" + System.nanoTime()).build()).getId();
        Long outro = analysisRepository.save(SoilAnalysisJpaEntity.builder().fieldId(1L).cycleId(10L)
                .fileName("c.pdf").objectKey("k-c-" + System.nanoTime()).build()).getId();
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(ligado).rowIndex(0).fieldId(2L).build());
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(outro).rowIndex(0).fieldId(3L).build());

        assertThat(adapter.listByCycleOrLinkedField(20L, 2L, new PageQuery(0, 10, List.of())).content())
                .extracting(SoilAnalysis::getId)
                .containsExactlyInAnyOrder(doCiclo, ligado);
    }
}
