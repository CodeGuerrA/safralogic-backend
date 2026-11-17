package com.safralogic.backend.modules.reports.application.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.facade.ReportModuleFacade.ReportFile;
import com.safralogic.backend.modules.reports.application.service.BuildReportSearchCriteriaService;
import com.safralogic.backend.modules.reports.application.service.RequestReportService;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.enums.ReportFailureCode;
import com.safralogic.backend.modules.reports.domain.enums.ReportStatus;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;

/** O PDF só sai do storage quando o relatório está pronto e é de quem pede. */
class ReportModuleFacadeImplTest {

    private final ReportFindPort findPort = mock(ReportFindPort.class);
    private final StorageReadPort storage = mock(StorageReadPort.class);
    private final ReportModuleFacade facade = new ReportModuleFacadeImpl(mock(RequestReportService.class), findPort,
            mock(ReportListPort.class), storage, mock(BuildReportSearchCriteriaService.class));

    private Report report(ReportStatus status) {
        return Report.builder().id(41L).fileName("relatorio-visit.pdf").objectKey("relatorios/41.pdf").status(status)
                .failureCode(status == ReportStatus.FAILED ? ReportFailureCode.GENERATION_ERROR : null).build();
    }

    @Test
    void ready_opensTheArchivedFile() {
        InputStream content = new ByteArrayInputStream(new byte[] { 37 });
        when(findPort.findByIdAndOwner(41L, "ana")).thenReturn(Optional.of(report(ReportStatus.READY)));
        when(storage.getObject("relatorios/41.pdf")).thenReturn(content);

        Optional<ReportFile> file = facade.openPdf(41L, "ana");

        assertThat(file).hasValueSatisfying(f -> {
            assertThat(f.fileName()).isEqualTo("relatorio-visit.pdf");
            assertThat(f.content()).isSameAs(content);
        });
    }

    @Test
    void generatingOrFailed_is409_withoutTouchingTheStorage() {
        when(findPort.findByIdAndOwner(41L, "ana")).thenReturn(Optional.of(report(ReportStatus.GENERATING)));
        when(findPort.findByIdAndOwner(42L, "ana")).thenReturn(Optional.of(report(ReportStatus.FAILED)));

        assertThatThrownBy(() -> facade.openPdf(41L, "ana")).isInstanceOf(ReportNotAvailableException.class)
                .extracting(e -> ((ReportNotAvailableException) e).getPublicCode()).isEqualTo("REPORT_NOT_READY");
        assertThatThrownBy(() -> facade.openPdf(42L, "ana")).isInstanceOf(ReportNotAvailableException.class)
                .extracting(e -> ((ReportNotAvailableException) e).getPublicCode()).isEqualTo("REPORT_FAILED");
        verifyNoInteractions(storage);
    }

    @Test
    void anotherUsersReport_isEmpty_withoutTouchingTheStorage() {
        when(findPort.findByIdAndOwner(41L, "bruno")).thenReturn(Optional.empty());

        assertThat(facade.openPdf(41L, "bruno")).isEmpty();
        verifyNoInteractions(storage);
    }
}
