package com.safralogic.backend.modules.reports.domain.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.safralogic.backend.modules.reports.domain.enums.ReportType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * Pedido de relatório já validado, como a aplicação o enxerga. O corpo da rota (ReportRequestDTO, com as
 * regras de validação e a documentação de cada campo) fica na camada de API e se converte nisto.
 */
@Getter
@Builder
@AllArgsConstructor
public class GenerateReportDomainRequest {

    private final Long farmId;
    private final List<Long> fieldIds;
    /** Nulo quando o talhão ainda não tem safra: visitas e operações são buscadas por talhão. */
    private final Long cycleId;
    private final ReportType type;
    /** Limite aberto quando nulo. */
    private final LocalDate periodStart;
    private final LocalDate periodEnd;
    private final String observation;
    private final boolean useAi;
    /** Identificador de envio do app; nulo quando o cliente não manda. */
    private final UUID clientRequestId;
}
