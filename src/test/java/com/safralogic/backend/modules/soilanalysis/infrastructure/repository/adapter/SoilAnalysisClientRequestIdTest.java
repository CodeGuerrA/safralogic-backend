package com.safralogic.backend.modules.soilanalysis.infrastructure.repository.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.safralogic.backend.modules.sync.application.facade.SyncDeletionRecorder;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.SoilAnalysisRepository;
import com.safralogic.backend.modules.soilanalysis.infrastructure.repository.mapper.SoilAnalysisPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.DuplicateClientRequestException;

/** Laudo enviado pelo app: a constraint barra o reenvio e a busca é sempre do dono. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:soil-analysis-client-request;DB_CLOSE_DELAY=-1;"
        + "INIT=CREATE DOMAIN IF NOT EXISTS JSONB AS JSON")
@Import({ SoilAnalysisPersistenceAdapter.class, SoilAnalysisPersistenceMapperImpl.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SoilAnalysisClientRequestIdTest {

    @MockitoBean private SyncDeletionRecorder syncDeletions; // a lápide tem teste próprio

    private final UUID key = UUID.randomUUID();

    @Autowired private SoilAnalysisPersistenceAdapter adapter;
    @Autowired private SoilAnalysisRepository repository;

    @AfterEach
    void clean() {
        repository.deleteAll();
    }

    private SoilAnalysis analysis(String createdBy, UUID requestId) {
        return SoilAnalysis.builder().fieldId(7L).cycleId(5L).fileName("laudo.pdf")
                .objectKey("analises/" + UUID.randomUUID() + ".pdf").extractionStatus(ExtractionStatus.PENDING)
                .createdBy(createdBy).clientRequestId(requestId).build();
    }

    @Test
    void findsTheReportOnlyForTheUserThatSentIt() {
        adapter.save(analysis("ana", key));

        assertThat(adapter.findByCreatorAndClientRequestId("ana", key)).isPresent();
        assertThat(adapter.findByCreatorAndClientRequestId("bruno", key)).isEmpty();
    }

    @Test
    void sameUserSameKey_isRejectedByTheConstraint_otherUserMayReuseTheUuid() {
        adapter.save(analysis("ana", key));

        assertThatThrownBy(() -> adapter.save(analysis("ana", key)))
                .isInstanceOf(DuplicateClientRequestException.class);
        adapter.save(analysis("bruno", key));
        adapter.save(analysis("ana", null));
        adapter.save(analysis("ana", null));

        assertThat(repository.count()).isEqualTo(4);
    }
}
