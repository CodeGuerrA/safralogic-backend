package com.safralogic.backend.modules.reports.application.facade;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.entity.Report;

/**
 * Entrada única do módulo de relatórios para a borda HTTP, como nos outros módulos do projeto. Toda
 * consulta é do dono: um id de outra pessoa não é encontrado.
 */
public interface ReportModuleFacade {

    /** Registra o pedido e responde sem esperar o PDF (RNF07). */
    Report request(GenerateReportDomainRequest request, String userId, String userName);

    Optional<Report> findOwned(Long id, String userId);

    List<Report> listOwned(String userId);

    Page<Report> listOwned(String userId, Pageable pageable);

    /**
     * O PDF arquivado do relatório. Vazio quando o relatório não é do usuário; ReportNotAvailableException
     * (409) quando ainda gera ou falhou, sem tocar no storage.
     */
    Optional<ReportFile> openPdf(Long id, String userId);

    record ReportFile(String fileName, InputStream content) {
    }
}
