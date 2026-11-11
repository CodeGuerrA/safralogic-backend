package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisNotFoundException;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisDeletePort;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisFindPort;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;

/**
 * O registro sai do banco primeiro; o PDF só depois. Se o banco falhar, o laudo não pode ficar
 * apontando para um arquivo que já foi apagado.
 */
@ExtendWith(MockitoExtension.class)
class DeleteSoilAnalysisServiceTest {

    @Mock private SoilAnalysisFindPort findPort;
    @Mock private SoilAnalysisDeletePort deletePort;
    @Mock private StorageDeletePort storageDeletePort;

    @InjectMocks private DeleteSoilAnalysisService service;

    private final SoilAnalysis report = SoilAnalysis.builder().id(5L).fieldId(7L).objectKey("analises/a.pdf").build();

    @Test
    void deletesTheRecordFirstAndTheFileAfter() {
        when(findPort.findById(5L)).thenReturn(Optional.of(report));

        service.execute(5L);

        InOrder order = inOrder(deletePort, storageDeletePort);
        order.verify(deletePort).delete(5L);
        order.verify(storageDeletePort).delete("analises/a.pdf");
    }

    @Test
    void databaseFailure_keepsTheFile() {
        when(findPort.findById(5L)).thenReturn(Optional.of(report));
        doThrow(new SoilAnalysisBusinessException(SoilAnalysisErrorCode.SOIL_ANALYSIS_DELETE_FAILED, "x"))
                .when(deletePort).delete(5L);

        assertThatThrownBy(() -> service.execute(5L)).isInstanceOf(SoilAnalysisBusinessException.class);

        verify(storageDeletePort, never()).delete("analises/a.pdf");
    }

    @Test
    void storageFailureAfterTheDelete_doesNotUndoNorFailTheRequest() {
        when(findPort.findById(5L)).thenReturn(Optional.of(report));
        doThrow(new RuntimeException("storage fora do ar")).when(storageDeletePort).delete("analises/a.pdf");

        service.execute(5L);

        verify(deletePort).delete(5L);
    }

    @Test
    void unknownReport_isNotFound() {
        when(findPort.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(9L)).isInstanceOf(SoilAnalysisNotFoundException.class);

        verify(deletePort, never()).delete(9L);
    }
}
