package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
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

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisLayerRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.entity.SoilAnalysisLayerJpaEntity;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;

/** O dia do laudo mais recente por talhão (alerta de laudo vencido): só laudo lido conta, e a amostra ligada também. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:soil-latest-report;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisPersistenceAdapter.class, SoilAnalysisPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilAnalysisLatestReportDateTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions;

    @Autowired private SoilAnalysisPersistenceAdapter adapter;
    @Autowired private SoilAnalysisRepository repository;
    @Autowired private SoilAnalysisLayerRepository layerRepository;

    @AfterEach
    void clean() {
        layerRepository.deleteAll();
        repository.deleteAll();
    }

    private Long report(Long fieldId, ExtractionStatus status) {
        return report(fieldId, status, "ana");
    }

    private Long report(Long fieldId, ExtractionStatus status, String createdBy) {
        return adapter.save(SoilAnalysis.builder().fieldId(fieldId).fileName("laudo.pdf")
                .objectKey("analises/" + UUID.randomUUID() + ".pdf").extractionStatus(status).createdBy(createdBy).build()).getId();
    }

    @Test
    void readReports_countPerField_unreadOnesDoNot() {
        report(1L, ExtractionStatus.EXTRACTED);
        report(2L, ExtractionStatus.REVIEWED);
        report(3L, ExtractionStatus.FAILED);
        report(4L, ExtractionStatus.PENDING);

        Map<Long, LocalDate> latest = adapter.latestReportDateByField();

        assertThat(latest).containsOnlyKeys(1L, 2L);
        assertThat(latest.get(1L)).isEqualTo(LocalDate.now());
    }

    @Test
    void twoOwners_eachFieldKeepsItsOwnReport_andOneOwnersFailedReportDoesNotHideTheOther() {
        report(1L, ExtractionStatus.EXTRACTED, "ana");
        report(2L, ExtractionStatus.REVIEWED, "bruno");
        report(2L, ExtractionStatus.FAILED, "bruno");
        report(3L, ExtractionStatus.FAILED, "carla"); // talhão só com laudo que a leitura não concluiu

        // o mapa é por talhão (o dono vem do talhão, na facade do field); talhão sem laudo lido não aparece
        assertThat(adapter.latestReportDateByField()).containsOnlyKeys(1L, 2L);
    }

    @Test
    void sampleLinkedToAnotherField_countsForThatField() {
        Long id = report(1L, ExtractionStatus.EXTRACTED);
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(id).rowIndex(0).fieldId(9L).build());

        assertThat(adapter.latestReportDateByField()).containsOnlyKeys(1L, 9L);
    }

    @Test
    void sampleLinkedToAnUnreadReport_doesNotCount() {
        Long id = report(1L, ExtractionStatus.FAILED);
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(id).rowIndex(0).fieldId(9L).build());

        assertThat(adapter.latestReportDateByField()).isEmpty();
    }

    @Test
    void forGivenFields_onlyThoseFieldsCome_inTheirOwnReportsAndInLinkedSamples() {
        report(1L, ExtractionStatus.EXTRACTED);
        report(2L, ExtractionStatus.EXTRACTED, "bruno");
        Long other = report(3L, ExtractionStatus.REVIEWED, "bruno");
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(other).rowIndex(0).fieldId(9L).build());

        assertThat(adapter.latestReportDateByField(java.util.List.of(1L, 9L))).containsOnlyKeys(1L, 9L);
        assertThat(adapter.latestReportDateByField(java.util.List.of(2L))).containsOnlyKeys(2L);
        assertThat(adapter.latestReportDateByField(java.util.List.of(4L))).isEmpty();
        assertThat(adapter.latestReportDateByField(java.util.List.of())).isEmpty();
    }

    @Test
    void forGivenFields_unreadReportsStillDoNotCount() {
        report(1L, ExtractionStatus.FAILED);

        assertThat(adapter.latestReportDateByField(java.util.List.of(1L))).isEmpty();
    }

    /** A granulometria (areia, silte e argila, sem teor químico) não é a análise química que vence em 24 meses. */
    private void granulometryLayer(Long reportId, Long linkedFieldId) {
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(reportId).rowIndex(0)
                .fieldId(linkedFieldId).clayPercent(new java.math.BigDecimal("36"))
                .sandPercent(new java.math.BigDecimal("26")).siltPercent(new java.math.BigDecimal("38")).build());
    }

    @Test
    void granulometryOnlyReport_doesNotCountAsTheChemicalAnalysis() {
        granulometryLayer(report(1L, ExtractionStatus.EXTRACTED), null);

        assertThat(adapter.latestReportDateByField()).isEmpty();
        assertThat(adapter.latestReportDateByField(java.util.List.of(1L))).isEmpty();
    }

    @Test
    void granulometryOnlyReport_withSampleLinkedToAnotherField_doesNotCountForThatField() {
        granulometryLayer(report(1L, ExtractionStatus.REVIEWED), 9L);

        assertThat(adapter.latestReportDateByField()).isEmpty();
        assertThat(adapter.latestReportDateByField(java.util.List.of(1L, 9L))).isEmpty();
    }

    @Test
    void reportWithChemistryAndGranulometry_stillCounts() {
        Long id = report(1L, ExtractionStatus.EXTRACTED);
        layerRepository.save(SoilAnalysisLayerJpaEntity.builder().soilAnalysisId(id).rowIndex(0)
                .calcium(new java.math.BigDecimal("2.5")).clayPercent(new java.math.BigDecimal("36"))
                .sandPercent(new java.math.BigDecimal("26")).siltPercent(new java.math.BigDecimal("38")).build());

        assertThat(adapter.latestReportDateByField()).containsOnlyKeys(1L);
    }

    @Test
    void granulometryOnlyReport_doesNotHideTheChemicalOneOfTheSameField() {
        report(1L, ExtractionStatus.EXTRACTED);
        granulometryLayer(report(1L, ExtractionStatus.EXTRACTED), null);

        assertThat(adapter.latestReportDateByField()).containsOnlyKeys(1L);
    }
}
