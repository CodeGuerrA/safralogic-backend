package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.safralogic.backend.modules.field.application.exception.FieldNotFoundException;
import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.field.application.facade.FieldModuleFacade;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.field.domain.enums.FieldErrorCode;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;

/**
 * Laudo com várias amostras (EXT-09): cada amostra é ligada ao talhão dela, da mesma
 * fazenda do laudo, e a profundidade que o laudo não traz é informada na ligação —
 * decisões do Carlos (30/09). A profundidade impressa no laudo nunca é trocada.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class LinkSoilSampleToFieldServiceTest {

    private static final String USER = "agronomo-1";

    @Mock private SoilAnalysisAccessGuard guard;
    @Mock private SoilAnalysisLayerReviewPort layerPort;
    @Mock private FieldModuleFacade fieldFacade;
    @InjectMocks private LinkSoilSampleToFieldService service;

    private final SoilAnalysisLayer amostra = SoilAnalysisLayer.builder().id(31L).soilAnalysisId(13L).rowIndex(2)
            .sampleLabel("122915/19").build();

    @BeforeEach
    void setUp() {
        when(guard.requireOwnedWritable(13L, USER)).thenReturn(SoilAnalysis.builder().id(13L).fieldId(1L).build());
        when(layerPort.findById(31L)).thenReturn(Optional.of(amostra));
        when(fieldFacade.findFieldById(1L, USER)).thenReturn(Field.builder().id(1L).farmId(3L).build());
        when(fieldFacade.findFieldById(2L, USER)).thenReturn(Field.builder().id(2L).farmId(3L).build());
        when(layerPort.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void ligaAAmostraAoTalhaoDaMesmaFazenda_comAProfundidadeInformada() {
        SoilAnalysisLayer ligada = service.execute(13L, 31L, 2L, 0, 20, USER);

        assertThat(ligada.getFieldId()).isEqualTo(2L);
        assertThat(ligada.getDepthFromCm()).isZero();
        assertThat(ligada.getDepthToCm()).isEqualTo(20);
        assertThat(ligada.getDepthFromLink()).isTrue();
    }

    @Test
    void talhaoDeOutraFazenda_eRecusado() {
        when(fieldFacade.findFieldById(9L, USER)).thenReturn(Field.builder().id(9L).farmId(4L).build());

        assertThatThrownBy(() -> service.execute(13L, 31L, 9L, 0, 20, USER))
                .isInstanceOf(SoilAnalysisBusinessException.class).hasMessageContaining("outra fazenda");
        verify(layerPort, never()).save(any());
    }

    @Test
    void talhaoDeOutroUsuario_naoEncontrado() {
        when(fieldFacade.findFieldById(8L, USER))
                .thenThrow(new FieldNotFoundException(FieldErrorCode.FIELD_NOT_FOUND, "Talhão não encontrado", 8L));

        assertThatThrownBy(() -> service.execute(13L, 31L, 8L, 0, 20, USER))
                .isInstanceOf(FieldNotFoundException.class);
    }

    /* A profundidade impressa é do laboratório: a ligação não a troca. */
    @Test
    void profundidadeDoLaudo_naoESobrescrita() {
        when(layerPort.findById(31L)).thenReturn(Optional.of(amostra.toBuilder().depthFromCm(0).depthToCm(20).build()));

        assertThatThrownBy(() -> service.execute(13L, 31L, 2L, 0, 10, USER))
                .isInstanceOf(SoilAnalysisBusinessException.class).hasMessageContaining("laudo já informa");
        assertThat(service.execute(13L, 31L, 2L, null, null, USER).getDepthToCm()).isEqualTo(20);
    }

    @Test
    void profundidadeInvalida_eRecusada() {
        assertThatThrownBy(() -> service.execute(13L, 31L, 2L, 20, 10, USER))
                .isInstanceOf(SoilAnalysisBusinessException.class);
        assertThatThrownBy(() -> service.execute(13L, 31L, 2L, 0, null, USER))
                .isInstanceOf(SoilAnalysisBusinessException.class);
    }

    /* Desligar tira o talhão e a profundidade que só existia por causa da ligação. */
    @Test
    void desligar_limpaATalhaoEAProfundidadeDaLigacao() {
        when(layerPort.findById(31L)).thenReturn(Optional.of(amostra.toBuilder().fieldId(2L).depthFromCm(0)
                .depthToCm(20).depthFromLink(true).build()));

        SoilAnalysisLayer desligada = service.execute(13L, 31L, null, null, null, USER);

        assertThat(desligada.getFieldId()).isNull();
        assertThat(desligada.getDepthFromCm()).isNull();
        assertThat(desligada.getDepthFromLink()).isNull();
    }

    @Test
    void camadaDeOutroLaudo_naoEncontrada() {
        when(layerPort.findById(31L)).thenReturn(Optional.of(amostra.toBuilder().soilAnalysisId(99L).build()));

        assertThatThrownBy(() -> service.execute(13L, 31L, 2L, 0, 20, USER))
                .isInstanceOf(SoilAnalysisBusinessException.class).hasMessageContaining("31");
    }

    @Test
    void reportOfACompletedCycle_isRefusedWith422_andNothingIsLinked() {
        when(guard.requireOwnedWritable(13L, USER)).thenThrow(ReadOnlyCycleFixture.refusal());

        assertThatThrownBy(() -> service.execute(13L, 31L, 2L, 0, 20, USER))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verify(layerPort, never()).save(any());
    }
}
