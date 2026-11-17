package com.safralogic.backend.modules.reports.application.facade;

import java.io.InputStream;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.dto.ReportView;

/**
 * Entrada única do módulo de relatórios para a borda HTTP, como nos outros módulos do projeto. Toda
 * consulta é do dono: um id de outra pessoa não é encontrado.
 */
public interface ReportModuleFacade {

    /** Tamanho máximo do texto da busca do histórico; acima disso, 400. Fonte única do limite. */
    int MAX_SEARCH_LENGTH = 100;

    /** Registra o pedido e responde sem esperar o PDF (RNF07). */
    ReportView request(GenerateReportDomainRequest request, String userId, String userName);

    Optional<ReportView> findOwned(Long id, String userId);

    List<ReportView> listOwned(String userId);

    /**
     * Página do histórico do dono. {@code search} (opcional, até {@value #MAX_SEARCH_LENGTH} caracteres) filtra por arquivo, talhão ou safra;
     * acima disso, ReportSearchTooLongException (400).
     */
    Page<ReportView> listOwned(String userId, String search, Pageable pageable);

    /**
     * O PDF arquivado do relatório. Vazio quando o relatório não é do usuário; ReportNotAvailableException
     * (409) quando ainda gera ou falhou, sem tocar no storage.
     */
    Optional<ReportFile> openPdf(Long id, String userId);

    record ReportFile(String fileName, InputStream content) {
    }
}
