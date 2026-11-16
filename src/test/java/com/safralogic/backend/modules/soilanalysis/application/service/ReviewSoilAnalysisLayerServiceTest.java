package com.safralogic.backend.modules.soilanalysis.application.service;

import com.safralogic.backend.modules.agrocalculator.infrastructure.adapter.SoilSampleCationComplexCalculator;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ConsistencyStatus;
import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;
import com.safralogic.backend.modules.soilanalysis.domain.enums.ExtractionStatus;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.soilanalysis.domain.service.CationConcentrationConverter;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerRangeChecker;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReconciler;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReviewer;
import com.safralogic.backend.modules.soilanalysis.domain.enums.LayerReadingUnit;
import com.safralogic.backend.modules.soilanalysis.domain.model.LayerReading;
import com.safralogic.backend.modules.soilanalysis.domain.service.LayerReadingConverter;

@ExtendWith(MockitoExtension.class)
class ReviewSoilAnalysisLayerServiceTest {

    private static final String OWNER = "agronomo-1";

    @Mock private SoilAnalysisAccessGuard guard;
    @Mock private SoilAnalysisLayerReviewPort layerPort;
    @Mock private SoilAnalysisSavePort savePort;

    private ReviewSoilAnalysisLayerService service;

    private final SoilAnalysis analysis = SoilAnalysis.builder()
            .id(1L).fieldId(7L).extractionStatus(ExtractionStatus.EXTRACTED).build();

    private final SoilAnalysisLayer layer = SoilAnalysisLayer.builder()
            .id(10L).soilAnalysisId(1L).rowIndex(0)
            .calcium(new BigDecimal("0.4")).magnesium(new BigDecimal("0.1"))
            .potassium(new BigDecimal("0.05")).aluminum(new BigDecimal("15"))
            .potentialAcidity(new BigDecimal("5.2"))
            .consistencyStatus(ConsistencyStatus.DIVERGENT)
            .indexChecks(List.of()).outOfRangeValues(List.of())
            .build();

    @BeforeEach
    void setUp() {
        LayerReviewer reviewer = new LayerReviewer(new LayerReconciler(new SoilSampleCationComplexCalculator()),
                new LayerRangeChecker(new CationConcentrationConverter()));
        service = new ReviewSoilAnalysisLayerService(guard, layerPort, savePort, reviewer,
                new LayerReadingConverter(new CationConcentrationConverter()));
    }

    @Test
    void validEdit_savesTheLayerAndMarksTheReportAsReviewedBy() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenReturn(analysis);
        when(layerPort.findById(10L)).thenReturn(Optional.of(layer));
        when(layerPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SoilAnalysisLayer saved = service.execute(1L, 10L,
                Map.of(EditableLayerField.ALUMINUM, new BigDecimal("1.5")), Map.of(), OWNER);

        assertThat(saved.getAluminum()).isEqualByComparingTo("1.5");
        assertThat(saved.getEditedFields()).containsEntry(EditableLayerField.ALUMINUM, new BigDecimal("15"));
        verify(guard).requireOwnedWritable(1L, OWNER);
        ArgumentCaptor<SoilAnalysis> reviewed = ArgumentCaptor.forClass(SoilAnalysis.class);
        verify(savePort).save(reviewed.capture());
        assertThat(reviewed.getValue().getExtractionStatus()).isEqualTo(ExtractionStatus.REVIEWED);
        assertThat(reviewed.getValue().getReviewedBy()).isEqualTo(OWNER);
        assertThat(reviewed.getValue().getReviewedAt()).isNotNull();
    }

    /* Talhão de outro usuário: a mesma recusa dos demais endpoints (404, sem revelar que existe). */
    @Test
    void fieldOfAnotherUser_isRefusedBeforeTouchingTheLayer() {
        when(guard.requireOwnedWritable(1L, "outro"))
                .thenThrow(new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L));

        assertThatThrownBy(() -> service.execute(1L, 10L, Map.of(), Map.of(), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verify(layerPort, never()).save(any());
        verify(savePort, never()).save(any());
    }

    /* A regra do domínio (negativo, casas demais) volta como 400 com o código da revisão. */
    @Test
    void valueTheFieldCannotKeep_isABadRequestAndNothingIsSaved() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenReturn(analysis);
        when(layerPort.findById(10L)).thenReturn(Optional.of(layer));

        assertThatThrownBy(() -> service.execute(1L, 10L,
                Map.of(EditableLayerField.PH_WATER, new BigDecimal("5.125")), Map.of(), OWNER))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(layerPort, never()).save(any());
        verify(savePort, never()).save(any());
    }

    /* Camada de outro laudo no mesmo pedido: não se corrige laudo alheio pelo id da camada. */
    @Test
    void layerOfAnotherReport_isNotFound() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenReturn(analysis);
        when(layerPort.findById(10L)).thenReturn(Optional.of(layer.toBuilder().soilAnalysisId(2L).build()));

        assertThatThrownBy(() -> service.execute(1L, 10L, Map.of(), Map.of(), OWNER))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        verify(layerPort, never()).save(any());
    }

    /* K impresso em mg/dm³: digitado como no laudo, gravado em cmolc (78 / 391,0 = 0,1995). */
    @Test
    void valueTypedInTheReportUnit_isConvertedAndKeptAsPrinted() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenReturn(analysis);
        when(layerPort.findById(10L)).thenReturn(Optional.of(layer));
        when(layerPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        SoilAnalysisLayer saved = service.execute(1L, 10L,
                Map.of(EditableLayerField.POTASSIUM, new BigDecimal("78")),
                Map.of(EditableLayerField.POTASSIUM, LayerReadingUnit.MG_DM3), OWNER);

        assertThat(saved.getPotassium()).isEqualByComparingTo("0.1995");
        assertThat(saved.getReadings()).containsEntry(EditableLayerField.POTASSIUM,
                new LayerReading(new BigDecimal("78"), LayerReadingUnit.MG_DM3));
    }

    @Test
    void unitThatTheFieldCannotHave_isABadRequest() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenReturn(analysis);
        when(layerPort.findById(10L)).thenReturn(Optional.of(layer));

        assertThatThrownBy(() -> service.execute(1L, 10L,
                Map.of(EditableLayerField.POTENTIAL_ACIDITY, new BigDecimal("52")),
                Map.of(EditableLayerField.POTENTIAL_ACIDITY, LayerReadingUnit.MG_DM3), OWNER))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(layerPort, never()).save(any());
    }

    @Test
    void unitForAFieldNotSent_isABadRequest() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenReturn(analysis);
        when(layerPort.findById(10L)).thenReturn(Optional.of(layer));

        assertThatThrownBy(() -> service.execute(1L, 10L, Map.of(),
                Map.of(EditableLayerField.POTASSIUM, LayerReadingUnit.MG_DM3), OWNER))
                .isInstanceOfSatisfying(SoilAnalysisBusinessException.class,
                        e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void reportOfACompletedCycle_isRefusedWith422_andNothingIsSaved() {
        when(guard.requireOwnedWritable(1L, OWNER)).thenThrow(ReadOnlyCycleFixture.refusal());

        assertThatThrownBy(() -> service.execute(1L, 10L,
                Map.of(EditableLayerField.ALUMINUM, new BigDecimal("1.5")), Map.of(), OWNER))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verify(layerPort, never()).save(any());
        verify(savePort, never()).save(any());
    }
}
