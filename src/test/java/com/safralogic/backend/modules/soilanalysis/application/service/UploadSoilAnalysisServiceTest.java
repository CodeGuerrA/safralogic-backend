package com.safralogic.backend.modules.soilanalysis.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.soilanalysis.application.exception.SoilAnalysisBusinessException;
import com.safralogic.backend.modules.soilanalysis.application.validator.SoilAnalysisPdfValidator;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.enums.SoilAnalysisErrorCode;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisSavePort;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;

@ExtendWith(MockitoExtension.class)
class UploadSoilAnalysisServiceTest {

    @Mock private SoilAnalysisPdfValidator pdfValidator;
    @Mock private SoilAnalysisSavePort savePort;
    @Mock private StorageUploadPort storageUploadPort;
    @Mock private CycleFindPort cycleFindPort;

    @InjectMocks
    private UploadSoilAnalysisService service;

    private MultipartFile mockFile() throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.getOriginalFilename()).thenReturn("analise.pdf");
        when(file.getBytes()).thenReturn(new byte[]{1, 2, 3});
        when(file.getContentType()).thenReturn("application/pdf");
        return file;
    }

    @Test
    void should_upload_pdf_and_persist_soil_analysis() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "analise.pdf", "application/pdf", new byte[]{1, 2, 3});

        SoilAnalysis expected = SoilAnalysis.builder()
                .id(1L)
                .fieldId(10L)
                .fileName("analise.pdf")
                .objectKey("analises-solo/2026-03-21-analise.pdf")
                .build();

        when(storageUploadPort.upload(any(byte[].class), eq("application/pdf"), anyString()))
                .thenReturn("analises-solo/2026-03-21-analise.pdf");
        when(cycleFindPort.findActiveByFieldId(10L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenReturn(expected);

        SoilAnalysis result = service.execute(10L, file);

        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getFieldId()).isEqualTo(10L);
        assertThat(result.getFileName()).isEqualTo("analise.pdf");

        verify(pdfValidator).validate(file);
        verify(storageUploadPort).upload(any(byte[].class), eq("application/pdf"), anyString());
        verify(savePort).save(any(SoilAnalysis.class));
    }

    @Test
    void should_throw_exception_when_validator_rejects_file() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "foto.jpg", "image/jpeg", new byte[]{1, 2, 3});

        doThrow(new SoilAnalysisBusinessException(
                SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE, "Tipo inválido"))
                .when(pdfValidator).validate(file);

        SoilAnalysisBusinessException ex = assertThrows(SoilAnalysisBusinessException.class,
                () -> service.execute(10L, file));

        assertThat(ex.getSoilAnalysisErrorCode()).isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_INVALID_FILE_TYPE);
        verifyNoInteractions(storageUploadPort, savePort);
    }

    @Test
    void should_throw_exception_when_storage_fails() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "analise.pdf", "application/pdf", new byte[]{1, 2, 3});

        when(storageUploadPort.upload(any(byte[].class), anyString(), anyString()))
                .thenThrow(new RuntimeException("MinIO indisponível"));

        SoilAnalysisBusinessException ex = assertThrows(SoilAnalysisBusinessException.class,
                () -> service.execute(10L, file));

        assertThat(ex.getSoilAnalysisErrorCode()).isEqualTo(SoilAnalysisErrorCode.SOIL_ANALYSIS_UPLOAD_FAILED);
        verifyNoInteractions(savePort);
    }

    @Test
    void should_link_active_cycle_when_one_exists() throws Exception {
        when(cycleFindPort.findActiveByFieldId(1L))
                .thenReturn(Optional.of(Cycle.builder().id(10L).build()));
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SoilAnalysis result = service.execute(1L, mockFile());

        assertThat(result.getCycleId()).isEqualTo(10L);
    }

    @Test
    void should_save_with_null_cycleId_when_no_active_cycle() throws Exception {
        when(cycleFindPort.findActiveByFieldId(1L)).thenReturn(Optional.empty());
        when(savePort.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SoilAnalysis result = service.execute(1L, mockFile());

        assertThat(result.getCycleId()).isNull();
    }
}
