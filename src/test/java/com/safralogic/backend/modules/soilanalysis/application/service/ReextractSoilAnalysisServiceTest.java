package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisUploadedEvent;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;

/**
 * Reprocessar relê o PDF e regrava as camadas: num laudo revisado, apagaria as
 * correções do agrônomo. Por isso pede confirmação explícita (force).
 */
@ExtendWith(MockitoExtension.class)
class ReextractSoilAnalysisServiceTest {

    @Mock private SoilAnalysisAccessGuard guard;
    @Mock private SoilAnalysisSavePort savePort;
    @Mock private ApplicationEventPublisher eventPublisher;

    private ReextractSoilAnalysisService service;

    @BeforeEach
    void setUp() {
        service = new ReextractSoilAnalysisService(guard, savePort, eventPublisher);
    }

    private void reportWithStatus(ExtractionStatus status) {
        when(guard.requireOwned(1L, "agronomo-1"))
                .thenReturn(SoilAnalysis.builder().id(1L).fieldId(7L).extractionStatus(status).build());
    }

    @Test
    void reviewedReport_withoutForce_isAConflictAndKeepsTheReview() {
        reportWithStatus(ExtractionStatus.REVIEWED);

        assertThatThrownBy(() -> service.execute(1L, false, "agronomo-1"))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(savePort, never()).save(any());
    }

    /* Leitura em andamento: outra releitura correria junto (duas chamadas pagas ao modelo). */
    @Test
    void pendingReport_isAConflict_evenWithForce() {
        reportWithStatus(ExtractionStatus.PENDING);

        assertThatThrownBy(() -> service.execute(1L, true, "agronomo-1"))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class, e -> {
                    assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(e.getSoilAnalysisErrorCode())
                            .isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_EXTRACTION_IN_PROGRESS);
                });
        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(savePort, never()).save(any());
    }

    @Test
    void reviewedReport_withForce_isReextracted() {
        reportWithStatus(ExtractionStatus.REVIEWED);

        service.execute(1L, true, "agronomo-1");

        verify(guard).requireOwned(1L, "agronomo-1");
        verifyQueuedAsPending();
    }

    @Test
    void notReviewedReport_isReextractedWithoutForce() {
        reportWithStatus(ExtractionStatus.FAILED);

        service.execute(1L, false, "agronomo-1");

        verifyQueuedAsPending();
    }

    /* A releitura não roda dentro da requisição: marca PENDING e publica o evento do pool do upload. */
    private void verifyQueuedAsPending() {
        ArgumentCaptor<SoilAnalysis> saved = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(saved.capture());
        assertThat(saved.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.PENDING);
        verify(eventPublisher).publishEvent(new SoilAnalysisUploadedEvent(1L, "agronomo-1"));
    }
}
