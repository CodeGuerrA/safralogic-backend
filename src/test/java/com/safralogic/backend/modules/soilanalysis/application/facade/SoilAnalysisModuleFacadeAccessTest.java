package com.safralogic.backend.modules.soilanalysis.application.facade;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;

import com.safralogic.backend.modules.cycle.application.exception.CycleBusinessException;
import com.safralogic.backend.modules.cycle.fixture.ReadOnlyCycleFixture;
import com.safralogic.backend.modules.farm.application.exception.FarmNotFoundException;
import com.safralogic.backend.modules.farm.domain.enums.FarmErrorCode;
import com.safralogic.backend.modules.soilanalysis.application.service.DeleteSoilAnalysisService;
import com.safralogic.backend.modules.soilanalysis.application.service.GetSoilAnalysisPdfService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesByCycleService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysesService;
import com.safralogic.backend.modules.soilanalysis.application.service.ListSoilAnalysisLayersService;
import com.safralogic.backend.modules.soilanalysis.application.service.SoilAnalysisAccessGuard;
import com.safralogic.backend.modules.soilanalysis.application.service.UploadSoilAnalysisService;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

/**
 * SEC-01: cada entrada do módulo confere a posse antes de agir. Outro usuário
 * recebe a recusa do guarda e nenhum serviço é chamado — em especial o excluir.
 */
@ExtendWith(MockitoExtension.class)
class SoilAnalysisModuleFacadeAccessTest {

    @Mock private SoilAnalysisAccessGuard guard;
    @Mock private UploadSoilAnalysisService uploadService;
    @Mock private ListSoilAnalysesByCycleService listByCycleService;
    @Mock private ListSoilAnalysesService listService;
    @Mock private DeleteSoilAnalysisService deleteService;
    @Mock private GetSoilAnalysisPdfService getPdfService;
    @Mock private ListSoilAnalysisLayersService listLayersService;

    @InjectMocks private SoilAnalysisModuleFacadeImpl facade;

    private static FarmNotFoundException notTheOwner() {
        return new FarmNotFoundException(FarmErrorCode.FARM_NOT_FOUND, "Fazenda não encontrada", 3L);
    }

    @Test
    void delete_ofAnotherUsersReport_deletesNothing() {
        when(guard.requireOwnedWritable(1L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.delete(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(deleteService);
    }

    @Test
    void delete_byTheOwner_checksBeforeDeleting() {
        when(guard.requireOwnedWritable(1L, "dono")).thenReturn(SoilAnalysis.builder().id(1L).fieldId(7L).build());

        facade.delete(1L, "dono");

        InOrder order = inOrder(guard, deleteService);
        order.verify(guard).requireOwnedWritable(1L, "dono");
        order.verify(deleteService).execute(1L);
    }

    @Test
    void pdf_ofAnotherUsersReport_isNotRead() {
        when(guard.requireOwnedByObjectKey("laudos/1.pdf", "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.getPdf("laudos/1.pdf", "outro")).isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(getPdfService);
    }

    @Test
    void upload_toAnotherUsersField_storesNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");

        assertThatThrownBy(() -> facade.upload(7L,
                new MockMultipartFile("file", "laudo.pdf", "application/pdf", new byte[] { 1 }), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        verifyNoInteractions(uploadService);
    }

    @Test
    void lists_andLayers_ofAnotherUser_readNothing() {
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");
        doThrow(notTheOwner()).when(guard).requireOwnedCycle(5L, "outro");
        when(guard.requireOwned(1L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> facade.listByField(7L, Pageable.unpaged(), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.listByCycle(5L, Pageable.unpaged(), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.listLayers(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> facade.findById(1L, "outro")).isInstanceOf(FarmNotFoundException.class);
        verify(listService, never()).execute(anyLong(), any());
        verify(listByCycleService, never()).execute(anyLong(), any());
        verify(listLayersService, never()).execute(anyLong());
        verify(guard, never()).requireOwnedByObjectKey(anyString(), anyString());
    }

    @Test
    void recordReader_ofAnotherUser_isRefusedBeforeLoadingAnyReportOrLayer() {
        SoilAnalysisRecordReader reader = facade;
        doThrow(notTheOwner()).when(guard).requireOwnedField(7L, "outro");
        when(guard.requireOwned(1L, "outro")).thenThrow(notTheOwner());

        assertThatThrownBy(() -> reader.listByField(7L, Pageable.unpaged(), "outro"))
                .isInstanceOf(FarmNotFoundException.class);
        assertThatThrownBy(() -> reader.listLayers(1L, "outro")).isInstanceOf(FarmNotFoundException.class);

        verifyNoInteractions(listService, listLayersService);
    }

    @Test
    void delete_ofAReportInACompletedCycle_deletesNothing_with422() {
        when(guard.requireOwnedWritable(1L, "dono")).thenThrow(ReadOnlyCycleFixture.refusal());

        assertThatThrownBy(() -> facade.delete(1L, "dono"))
                .isInstanceOfSatisfying(CycleBusinessException.class, ReadOnlyCycleFixture::assertIsReadOnlyRefusal);
        verifyNoInteractions(deleteService);
    }
}
