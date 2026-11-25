package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import com.safralogic.backend.modules.sync.domain.enums.SyncEntity;

/** Excluir o laudo leva as camadas dele na mesma transação: não há chave estrangeira que as apague. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:soil-analysis-delete;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisPersistenceAdapter.class, SoilAnalysisPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilAnalysisDeleteWithLayersTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions;

    @Autowired private SoilAnalysisPersistenceAdapter adapter;
    @Autowired private SoilAnalysisRepository analysisRepository;
    @Autowired private SoilAnalysisLayerRepository layerRepository;

    @AfterEach
    void clean() {
        layerRepository.deleteAll();
        analysisRepository.deleteAll();
    }

    private Long analysisWithLayers(String key, int layers) {
        Long id = analysisRepository.save(SoilAnalysisJpaEntity.builder().fieldId(1L).fileName("laudo.pdf")
                .objectKey(key + UUID.randomUUID()).extractionStatus(ExtractionStatus.EXTRACTED).build()).getId();
        for (int i = 0; i < layers; i++) {
            layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(id).rowIndex(i).build());
        }
        return id;
    }

    @Test
    void delete_removesTheReportAndOnlyItsLayers_andRecordsTheTombstonesOfBoth() {
        Long doomed = analysisWithLayers("a", 2);
        Long kept = analysisWithLayers("b", 1);
        List<Long> doomedLayerIds = layerRepository.findIdsBySoilAnalysisId(doomed);

        adapter.delete(doomed);

        assertThat(analysisRepository.findById(doomed)).isEmpty();
        assertThat(layerRepository.findAllBySoilAnalysisId(doomed)).isEmpty();
        assertThat(layerRepository.findAllBySoilAnalysisId(kept)).hasSize(1);
        verify(syncDeletions).recordDeleted(SyncEntity.SOIL_ANALYSIS_LAYER, doomedLayerIds);
        verify(syncDeletions).recordDeleted(SyncEntity.SOIL_ANALYSIS, List.of(doomed));
    }
}
