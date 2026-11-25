package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter.SoilAnalysisPersistenceAdapter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter.SoilAnalysisLayerPersistenceAdapter;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisLayerPersistenceMapperImpl;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;

/**
 * Reprocessar um laudo já lido troca as camadas: apagar as antigas exige
 * transação (sem ela o Spring Data recusa o remove), e a linha nova tem a mesma
 * chave (laudo, linha) da apagada — o delete precisa chegar ao banco antes do
 * insert. O teste roda SEM a transação do @DataJpaTest, como o serviço roda de
 * verdade (a chamada à IA fica fora de transação de propósito).
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
// raw_extraction é jsonb no Postgres: no H2, um domínio equivalente.
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:extraction-writer;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisExtractionWriter.class, SoilAnalysisPersistenceAdapter.class,
        SoilAnalysisPersistenceMapperImpl.class, SoilAnalysisLayerPersistenceAdapter.class,
        SoilAnalysisLayerPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilAnalysisExtractionWriterTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions;
    @MockitoBean private IfMatchPrecondition ifMatch; // a lápide tem teste próprio, no Postgres
    @Autowired private SoilAnalysisExtractionWriter writer;
    @Autowired private SoilAnalysisRepository analysisRepository;
    @Autowired private SoilAnalysisLayerRepository layerRepository;

    private Long analysisId;

    @BeforeEach
    void readOnce() {
        analysisId = analysisRepository.save(SoilAnalysisJpaEntity.builder()
                .fieldId(1L).fileName("laudo.pdf").objectKey("k-" + System.nanoTime())
                .extractionStatus(ExtractionStatus.EXTRACTED).build()).getId();
        layerRepository.save(layer(new BigDecimal("0.3")));
    }

    @AfterEach
    void clean() {
        layerRepository.deleteAll();
        analysisRepository.deleteAll();
    }

    private SoilAnalysisLayerJpaEntity layer(BigDecimal potassium) {
        return SoilAnalysisLayerJpaEntity.builder()
                .soilAnalysisId(analysisId).rowIndex(0).depthFromCm(0).depthToCm(20)
                .potassium(potassium)
                .readings(Map.of(EditableLayerField.POTASSIUM,
                        new LayerReading(new BigDecimal("78"), LayerReadingUnit.MG_DM3)))
                .build();
    }

    private SoilAnalysisLayer domainLayer(BigDecimal potassium) {
        return SoilAnalysisLayer.builder()
                .soilAnalysisId(analysisId).rowIndex(0).depthFromCm(0).depthToCm(20)
                .potassium(potassium)
                .readings(Map.of(EditableLayerField.POTASSIUM,
                        new LayerReading(new BigDecimal("78"), LayerReadingUnit.MG_DM3)))
                .build();
    }

    @Test
    void rereading_replacesTheLayersAndMarksTheReportExtracted() {
        SoilAnalysis reviewed = SoilAnalysis.builder().id(analysisId).fieldId(1L).fileName("laudo.pdf")
                .objectKey(analysisRepository.findById(analysisId).orElseThrow().getObjectKey())
                .extractionStatus(ExtractionStatus.EXTRACTED).labName("Lab X").build();

        writer.replace(analysisId, List.of(domainLayer(new BigDecimal("0.1995"))), reviewed);

        List<SoilAnalysisLayerJpaEntity> layers = layerRepository.findAll();
        assertThat(layers).hasSize(1);
        assertThat(layers.get(0).getPotassium()).isEqualByComparingTo("0.1995");
        assertThat(layers.get(0).getReadings()).containsEntry(EditableLayerField.POTASSIUM,
                new LayerReading(new BigDecimal("78"), LayerReadingUnit.MG_DM3));
        assertThat(analysisRepository.findById(analysisId).orElseThrow().getLabName()).isEqualTo("Lab X");
    }

    /*
     * EXT-09: reler o laudo não pode desfazer o trabalho de ligar as amostras. A ligação
     * segue pela identificação da amostra, a mesma entre leituras do mesmo PDF.
     */
    @Test
    void rereading_keepsEachSampleLinkBySampleLabel() {
        layerRepository.deleteAll();
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(analysisId).rowIndex(0)
                .sampleLabel("122913/19").fieldId(2L).depthFromCm(0).depthToCm(20).depthFromLink(true).build());
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(analysisId).rowIndex(1)
                .sampleLabel("122914/19").build());
        SoilAnalysis report = SoilAnalysis.builder().id(analysisId).fieldId(1L).fileName("laudo.pdf")
                .objectKey(analysisRepository.findById(analysisId).orElseThrow().getObjectKey())
                .extractionStatus(ExtractionStatus.EXTRACTED).build();

        writer.replace(analysisId, List.of(
                SoilAnalysisLayer.builder().soilAnalysisId(analysisId).rowIndex(0).sampleLabel("122913/19").build(),
                SoilAnalysisLayer.builder().soilAnalysisId(analysisId).rowIndex(1).sampleLabel("122914/19").build()),
                report);

        List<SoilAnalysisLayerJpaEntity> reread = layerRepository.findAllBySoilAnalysisId(analysisId).stream()
                .sorted(Comparator.comparing(SoilAnalysisLayerJpaEntity::getRowIndex)).toList();
        assertThat(reread.get(0).getFieldId()).isEqualTo(2L);
        assertThat(reread.get(0).getDepthFromCm()).isZero();
        assertThat(reread.get(0).getDepthToCm()).isEqualTo(20);
        assertThat(reread.get(0).getDepthFromLink()).isTrue();
        assertThat(reread.get(1).getFieldId()).isNull();
    }
}
