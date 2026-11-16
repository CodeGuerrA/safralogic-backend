package com.safralogic.backend.modules.reports.application.facade;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.application.service.ReportEmailService;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Delivery;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Draft;
import com.safralogic.backend.modules.reports.application.service.ReportEmailService.Sender;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.dto.RenderedReportEmail;
import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.service.RequestReportService;
import com.safralogic.backend.modules.reports.domain.entity.Report;
import com.safralogic.backend.modules.reports.domain.port.ReportFindPort;
import com.safralogic.backend.modules.reports.domain.port.ReportListPort;
import com.safralogic.backend.modules.storage.domain.port.StorageReadPort;
import com.safralogic.backend.shared.pagination.SpringPages;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ReportModuleFacadeImpl implements ReportModuleFacade {

    private final RequestReportService requestReportService;
    private final ReportFindPort reportFindPort;
    private final ReportListPort reportListPort;
    private final StorageReadPort storageReadPort;
    private final ReportEmailService emailService;

    @Override
    public Report request(GenerateReportDomainRequest request, String userId, String userName) {
        return requestReportService.request(request, userId, userName);
    }

    @Override
    public Optional<Report> findOwned(Long id, String userId) {
        // A autorização está na consulta: id de outro dono simplesmente não é encontrado.
        return reportFindPort.findByIdAndOwner(id, userId);
    }

    @Override
    public List<Report> listOwned(String userId) {
        return reportListPort.listByOwner(userId);
    }

    @Override
    public Page<Report> listOwned(String userId, Pageable pageable) {
        return SpringPages.toPage(reportListPort.listByOwner(userId, SpringPages.toQuery(pageable)), pageable);
    }

    @Override
    public Optional<ReportFile> openPdf(Long id, String userId) {
        return findOwned(id, userId).map(report -> {
            if (!report.isReady()) {
                throw new ReportNotAvailableException(report.getId(), report.getStatus());
            }
            return new ReportFile(report.getFileName(), storageReadPort.getObject(report.getObjectKey()));
        });
    }

    @Override
    public Draft emailDraft(Long reportId, String userId) {
        return emailService.draft(reportId, userId);
    }

    @Override
    public RenderedReportEmail previewEmail(Long reportId, String subject, String message, Sender sender,
            String userId) {
        return emailService.preview(reportId, subject, message, sender, userId);
    }

    @Override
    public Delivery sendEmail(Long reportId, String subject, String message, Sender sender, String userId) {
        return emailService.send(reportId, subject, message, sender, userId);
    }
}
