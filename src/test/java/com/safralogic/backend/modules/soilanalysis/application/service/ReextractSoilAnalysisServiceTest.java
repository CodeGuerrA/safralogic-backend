package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;

/**
 * Reprocessar relê o PDF e regrava as camadas: num laudo revisado, apagaria as
 * correções do agrônomo. Por isso pede confirmação explícita (force).
 */
@ExtendWith(MockitoExtension.class)
class ReextractSoilAnalysisServiceTest {

    @Mock private FindSoilAnalysisService findSoilAnalysisService;
    @Mock private FieldModuleFacade fieldModuleFacade;
    @Mock private ExtractSoilAnalysisService extractService;

    private ReextractSoilAnalysisService service;

    @BeforeEach
    void setUp() {
        service = new ReextractSoilAnalysisService(findSoilAnalysisService, fieldModuleFacade, extractService);
    }

    private void reportWithStatus(ExtractionStatus status) {
        when(findSoilAnalysisService.execute(1L))
                .thenReturn(SoilAnalysis.builder().id(1L).fieldId(7L).extractionStatus(status).build());
    }

    @Test
    void reviewedReport_withoutForce_isAConflictAndKeepsTheReview() {
        reportWithStatus(ExtractionStatus.REVIEWED);

        assertThatThrownBy(() -> service.execute(1L, false, "agronomo-1"))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(extractService, never()).execute(anyLong());
    }

    @Test
    void reviewedReport_withForce_isReextracted() {
        reportWithStatus(ExtractionStatus.REVIEWED);

        service.execute(1L, true, "agronomo-1");

        verify(fieldModuleFacade).findFieldById(7L, "agronomo-1");
        verify(extractService).execute(1L);
    }

    @Test
    void notReviewedReport_isReextractedWithoutForce() {
        reportWithStatus(ExtractionStatus.FAILED);

        service.execute(1L, false, "agronomo-1");

        verify(extractService).execute(1L);
    }
}
