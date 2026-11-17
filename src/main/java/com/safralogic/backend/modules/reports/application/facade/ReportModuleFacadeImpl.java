package com.safralogic.backend.modules.reports.application.facade;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.dto.ReportView;
import com.safralogic.backend.modules.reports.application.exception.ReportNotAvailableException;
import com.safralogic.backend.modules.reports.application.exception.ReportSearchTooLongException;
import com.safralogic.backend.modules.reports.application.service.BuildReportSearchCriteriaService;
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
    private final BuildReportSearchCriteriaService searchCriteriaService;

    @Override
    public ReportView request(GenerateReportDomainRequest request, String userId, String userName) {
        return ReportView.from(requestReportService.request(request, userId, userName));
    }

    @Override
    public Optional<ReportView> findOwned(Long id, String userId) {
        // A autorização está na consulta: id de outro dono simplesmente não é encontrado.
        return reportFindPort.findByIdAndOwner(id, userId).map(ReportView::from);
    }

    @Override
    public List<ReportView> listOwned(String userId) {
        return reportListPort.listByOwner(userId).stream().map(ReportView::from).toList();
    }

    @Override
    public Page<ReportView> listOwned(String userId, String search, Pageable pageable) {
        String term = search == null || search.isBlank() ? null : search.trim();
        if (term != null && term.length() > MAX_SEARCH_LENGTH) {
            throw new ReportSearchTooLongException();
        }
        return SpringPages.toPage(reportListPort.listByOwner(userId,
                term == null ? null : searchCriteriaService.build(userId, term), SpringPages.toQuery(pageable)),
                pageable).map(ReportView::from);
    }

    @Override
    public Optional<ReportFile> openPdf(Long id, String userId) {
        return reportFindPort.findByIdAndOwner(id, userId).map(report -> {
            if (!report.isReady()) {
                throw new ReportNotAvailableException(report.getId(), report.getStatus());
            }
            return new ReportFile(report.getFileName(), storageReadPort.getObject(report.getObjectKey()));
        });
    }
}
