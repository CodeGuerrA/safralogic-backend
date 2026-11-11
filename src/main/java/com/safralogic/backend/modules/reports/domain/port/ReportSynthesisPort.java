package com.safralogic.backend.modules.reports.domain.port;

import java.util.Optional;

import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;

/**
 * Síntese em texto do relatório, escrita por quem souber escrevê-la (hoje, o módulo de IA). O relatório
 * define o que precisa; quem implementa depende desta porta, e não o contrário.
 */
public interface ReportSynthesisPort {

    /** A síntese, ou vazio quando ela não pôde ser produzida: quem chama cai para o relatório sem ela. */
    Optional<AiReportResponseDTO> synthesize(GenerateReportDomainRequest request, String userId);
}
