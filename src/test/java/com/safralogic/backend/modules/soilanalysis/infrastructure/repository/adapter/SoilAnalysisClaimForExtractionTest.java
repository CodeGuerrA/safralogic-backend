package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;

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
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;

/**
 * Releitura do laudo: dois cliques no mesmo instante não podem ganhar os dois. A marcação PENDING é
 * um UPDATE condicional; só quem muda a linha ganha o direito de disparar a leitura paga.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:soil-analysis-claim;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisPersistenceAdapter.class, SoilAnalysisPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilAnalysisClaimForExtractionTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions;

    @Autowired private SoilAnalysisPersistenceAdapter adapter;
    @Autowired private SoilAnalysisRepository repository;

    @AfterEach
    void clean() {
        repository.deleteAll();
    }

    private Long saved(ExtractionStatus status) {
        return adapter.save(SoilAnalysis.builder().fieldId(7L).cycleId(5L).fileName("laudo.pdf")
                .objectKey("analises/" + UUID.randomUUID() + ".pdf").extractionStatus(status)
                .createdBy("ana").build()).getId();
    }

    private ExtractionStatus statusOf(Long id) {
        return repository.findById(id).orElseThrow().getExtractionStatus();
    }

    @Test
    void idleReport_isClaimedOnce_andTheSecondClaimLoses() {
        Long id = saved(ExtractionStatus.EXTRACTED);

        assertThat(adapter.claimForExtraction(id)).isTrue();
        assertThat(statusOf(id)).isEqualTo(ExtractionStatus.PENDING);
        assertThat(adapter.claimForExtraction(id)).isFalse();
    }

    @Test
    void reportWithoutStatus_canBeClaimed() {
        Long id = saved(null);

        assertThat(adapter.claimForExtraction(id)).isTrue();
        assertThat(statusOf(id)).isEqualTo(ExtractionStatus.PENDING);
    }

    @Test
    void claim_movesTheUpdatedAtSoTheAppSeesTheChange() {
        Long id = saved(ExtractionStatus.FAILED);
        assertThat(repository.findById(id).orElseThrow().getUpdatedAt()).isNull();

        adapter.claimForExtraction(id);

        assertThat(repository.findById(id).orElseThrow().getUpdatedAt()).isNotNull();
    }

    @Test
    void unknownReport_isNotClaimed() {
        assertThat(adapter.claimForExtraction(999_999L)).isFalse();
    }
}
