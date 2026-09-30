package com.safralogic.backend.modules.agrocalculator.application.listener;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.agrocalculator.application.service.GenerateSoilDiagnosisService;
import com.safralogic.backend.modules.soilanalysis.application.event.SoilAnalysisExtractedEvent;

/** O diagnóstico automático nunca derruba a leitura do laudo (INT-02). */
@ExtendWith(MockitoExtension.class)
class SoilAnalysisExtractedListenerTest {

    @Mock private GenerateSoilDiagnosisService diagnosisService;
    @InjectMocks private SoilAnalysisExtractedListener listener;

    @Test
    void laudoLido_geraODiagnosticoEmNomeDoDono() {
        listener.onSoilAnalysisExtracted(new SoilAnalysisExtractedEvent(14L, "agronomo-1"));

        verify(diagnosisService).generate(14L, "agronomo-1");
    }

    @Test
    void falhaNoDiagnostico_naoPropaga() {
        when(diagnosisService.generate(14L, "agronomo-1")).thenThrow(new IllegalStateException("talhão sumiu"));

        assertThatCode(() -> listener.onSoilAnalysisExtracted(new SoilAnalysisExtractedEvent(14L, "agronomo-1")))
                .doesNotThrowAnyException();
    }

    @Test
    void semDono_naoGera() {
        listener.onSoilAnalysisExtracted(new SoilAnalysisExtractedEvent(14L, null));

        verify(diagnosisService, never()).generate(any(), any());
    }
}
