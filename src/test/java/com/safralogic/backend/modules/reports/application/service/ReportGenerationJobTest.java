package com.safralogic.backend.modules.reports.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.retry.support.RetryTemplate;

import com.safralogic.backend.modules.ai.application.worker.reports.ReportWorker;
import com.safralogic.backend.modules.reports.api.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;
import com.safralogic.backend.modules.reports.application.event.ReportRequestedEvent;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.enums.ReportType;
import com.safralogic.backend.modules.reports.domain.port.ReportGenerationPort;
import com.safralogic.backend.modules.reports.domain.port.ReportSavePort;
import com.safralogic.backend.modules.reports.infrastructure.config.ReportAsyncConfig;
import com.safralogic.backend.modules.storage.domain.port.StorageUploadPort;

/**
 * Montagem em segundo plano: o PDF é montado uma vez (a IA nunca é chamada de novo), só o arquivamento é
 * retentado, e todo fim de linha deixa o pedido READY ou FAILED, nunca preso em GENERATING. A IA aqui é
 * um mock: nenhum teste chama modelo pago.
 */
class ReportGenerationJobTest {

    private static final byte[] PDF = { 37, 80, 68, 70 };

    private final ReportDataLoader dataLoader = mock(ReportDataLoader.class);
    private final ReportPdfBuilder pdfBuilder = mock(ReportPdfBuilder.class);
    private final ReportWorker reportWorker = mock(ReportWorker.class);
    private final StorageUploadPort upload = mock(StorageUploadPort.class);
    private final ReportGenerationPort generationPort = mock(ReportGenerationPort.class);
    private final ReportSavePort savePort = mock(ReportSavePort.class);

    private final Report pending = Report.builder().id(9L).objectKey("relatorios/9.pdf").generatedBy("ana")
            .status(ReportStatus.GENERATING).build();

    private ReportGenerationJob job(RetryTemplate retry) {
        return new ReportGenerationJob(new BuildReportPdfService(dataLoader, pdfBuilder, reportWorker),
                new StoreGeneratedReportService(upload, savePort), generationPort, savePort, retry);
    }

    private static RetryTemplate threeAttemptsWithoutWaiting() {
        return RetryTemplate.builder().maxAttempts(3).noBackoff().retryOn(RuntimeException.class).build();
    }

    private ReportRequestedEvent event(boolean useAi) {
        return new ReportRequestedEvent(9L, ReportRequestDTO.builder().farmId(1L).fieldIds(List.of(2L)).cycleId(3L)
                .type(ReportType.VISIT).useAi(useAi).build());
    }

    @BeforeEach
    void setUp() {
        when(generationPort.findById(9L)).thenReturn(Optional.of(pending));
        when(savePort.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private Report lastSaved() {
        ArgumentCaptor<Report> saved = ArgumentCaptor.forClass(Report.class);
        verify(savePort, atLeastOnce()).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void builtAndArchived_isReady_inTheKeyReservedByTheRequest() throws Exception {
        when(pdfBuilder.buildReport(any(), any())).thenReturn(PDF);

        job(threeAttemptsWithoutWaiting()).generate(event(false));

        verify(upload).upload(PDF, "application/pdf", "relatorios/9.pdf");
        assertThat(lastSaved().getStatus()).isEqualTo(ReportStatus.READY);
    }

    @Test
    void storageFailsTwiceThenAccepts_isReady_andTheAiIsCalledOnlyOnce() throws Exception {
        when(reportWorker.generateSynthesizedReport(any(), eq("ana"))).thenReturn(Optional.of(new AiReportResponseDTO()));
        when(pdfBuilder.buildAiReport(any(), any(), any())).thenReturn(PDF);
        when(upload.upload(any(), anyString(), anyString()))
                .thenThrow(new IllegalStateException("storage fora"))
                .thenThrow(new IllegalStateException("storage fora"))
                .thenReturn("relatorios/9.pdf");

        job(threeAttemptsWithoutWaiting()).generate(event(true));

        verify(upload, times(3)).upload(PDF, "application/pdf", "relatorios/9.pdf");
        verify(reportWorker, times(1)).generateSynthesizedReport(any(), eq("ana"));
        assertThat(lastSaved().getStatus()).isEqualTo(ReportStatus.READY);
    }

    @Test
    void storageNeverAccepts_isFailedAsStorageUnavailable_afterTheConfiguredAttempts() throws Exception {
        when(pdfBuilder.buildReport(any(), any())).thenReturn(PDF);
        when(upload.upload(any(), anyString(), anyString())).thenThrow(new IllegalStateException("storage fora"));

        // A política de produção (3 tentativas, esperas de 1 s e 2 s), não uma cópia dela.
        job(new ReportAsyncConfig().reportArchiveRetry()).generate(event(false));

        verify(upload, times(3)).upload(any(), anyString(), anyString());
        assertThat(lastSaved().getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(lastSaved().getFailureCode()).isEqualTo(ReportFailureCode.STORAGE_UNAVAILABLE);
    }

    @Test
    void pdfThatCannotBeBuilt_isFailedAsGenerationError_withoutRetryingNorUploading() throws Exception {
        when(pdfBuilder.buildReport(any(), any())).thenThrow(new IOException("fonte ausente"));

        job(threeAttemptsWithoutWaiting()).generate(event(false));

        verify(pdfBuilder, times(1)).buildReport(any(), any());
        verifyNoInteractions(upload);
        assertThat(lastSaved().getFailureCode()).isEqualTo(ReportFailureCode.GENERATION_ERROR);
    }

    @Test
    void aiUnavailable_stillDeliversTheReportWithoutTheSynthesis() throws Exception {
        when(reportWorker.generateSynthesizedReport(any(), eq("ana"))).thenReturn(Optional.empty());
        when(pdfBuilder.buildReport(any(), any())).thenReturn(PDF);

        job(threeAttemptsWithoutWaiting()).generate(event(true));

        verify(pdfBuilder, never()).buildAiReport(any(), any(), any());
        assertThat(lastSaved().getStatus()).isEqualTo(ReportStatus.READY);
    }

    @Test
    void requestNoLongerGenerating_isLeftAlone() {
        when(generationPort.findById(9L)).thenReturn(Optional.of(pending.markFailed(ReportFailureCode.INTERRUPTED)));

        job(threeAttemptsWithoutWaiting()).generate(event(false));

        verifyNoInteractions(dataLoader, pdfBuilder, upload);
        verify(savePort, never()).save(any());
    }

    @Test
    void errorThatIsNotAnException_isFailedAsGenerationError_notLeftGenerating() throws Exception {
        when(pdfBuilder.buildReport(any(), any())).thenThrow(new OutOfMemoryError("fotos demais"));

        job(threeAttemptsWithoutWaiting()).generate(event(false));

        verifyNoInteractions(upload);
        assertThat(lastSaved().getStatus()).isEqualTo(ReportStatus.FAILED);
        assertThat(lastSaved().getFailureCode()).isEqualTo(ReportFailureCode.GENERATION_ERROR);
    }

    @Test
    void failureThatCannotBeRecorded_doesNotBlowUpTheJob_theScheduledRecoveryFinishesIt() throws Exception {
        when(pdfBuilder.buildReport(any(), any())).thenThrow(new IOException("fonte ausente"));
        when(savePort.save(any())).thenThrow(new IllegalStateException("banco fora"));

        assertThatCode(() -> job(threeAttemptsWithoutWaiting()).generate(event(false))).doesNotThrowAnyException();
    }

    @Test
    void storageFailureThatCannotBeRecorded_doesNotBlowUpTheJobEither() throws Exception {
        when(pdfBuilder.buildReport(any(), any())).thenReturn(PDF);
        when(upload.upload(any(), anyString(), anyString())).thenThrow(new IllegalStateException("storage fora"));
        when(savePort.save(any())).thenThrow(new IllegalStateException("banco fora"));

        assertThatCode(() -> job(threeAttemptsWithoutWaiting()).generate(event(false))).doesNotThrowAnyException();
    }
}
