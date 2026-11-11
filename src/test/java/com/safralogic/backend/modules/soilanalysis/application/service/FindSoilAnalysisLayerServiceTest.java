package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.application.facade.LayerWithReport;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysisLayer;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisLayerReviewPort;

/**
 * A camada do laudo de onde vieram os teores de um cálculo (CALC-11). A posse é a do
 * laudo dela, conferida antes de devolver: outro usuário recebe "não encontrado".
 */
@ExtendWith(MockitoExtension.class)
class FindSoilAnalysisLayerServiceTest {

    @Mock private SoilAnalysisLayerReviewPort layerPort;
    @Mock private SoilAnalysisAccessGuard guard;

    @InjectMocks private FindSoilAnalysisLayerService service;

    private final SoilAnalysisLayer layer = SoilAnalysisLayer.builder().id(30L).soilAnalysisId(3L).rowIndex(0).build();
    private final SoilAnalysis analysis = SoilAnalysis.builder().id(3L).fieldId(7L).fileName("laudo.pdf").build();

    @Test
    void owner_getsTheLayerAndItsReport() {
        when(layerPort.findById(30L)).thenReturn(Optional.of(layer));
        when(guard.requireOwned(3L, "dono")).thenReturn(analysis);

        LayerWithReport found = service.execute(30L, "dono");

        assertThat(found.layer()).isSameAs(layer);
        assertThat(found.report()).isSameAs(analysis);
    }

    @Test
    void anotherUser_isRefusedAsNotFound() {
        when(layerPort.findById(30L)).thenReturn(Optional.of(layer));
        when(guard.requireOwned(3L, "outro")).thenThrow(new SoilAnalysisNotFoundException(3L));

        assertThatThrownBy(() -> service.execute(30L, "outro")).isInstanceOf(SoilAnalysisNotFoundException.class);
    }

    @Test
    void missingLayer_isNotFound() {
        when(layerPort.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(99L, "dono")).isInstanceOf(SoilAnalysisBusinessException.class)
                .hasMessageContaining("99");
    }

    @Test
    void layerOfAnotherReport_isNotFound_evenForTheOwner() {
        when(layerPort.findById(30L)).thenReturn(Optional.of(layer));
        when(guard.requireOwned(3L, "dono")).thenReturn(analysis);

        assertThatThrownBy(() -> service.execute(99L, 30L, "dono")).isInstanceOf(SoilAnalysisBusinessException.class)
                .hasMessageContaining("não é do laudo 99");
    }

    @Test
    void layerOfTheRequestedReport_isReturned() {
        when(layerPort.findById(30L)).thenReturn(Optional.of(layer));
        when(guard.requireOwned(3L, "dono")).thenReturn(analysis);

        assertThat(service.execute(3L, 30L, "dono").layer()).isSameAs(layer);
    }
}
