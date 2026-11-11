package com.safralogic.backend.modules.reports.application.service;

import java.io.IOException;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.port.ReportSynthesisPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Monta o PDF do pedido, com ou sem a síntese da IA. Só monta: arquivar e mudar a situação é do
 * ReportGenerationJob.
 *
 * <p>Falha da IA degrada para o relatório sem síntese, em vez de derrubar a geração inteira ou imprimir a
 * exceção dentro do documento. Relatório sem síntese é útil; relatório com mensagem de erro no corpo, não.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BuildReportPdfService {

    private final ReportDataLoader dataLoader;
    private final ReportPdfBuilder pdfBuilder;
    private final ReportSynthesisPort synthesisPort;

    public byte[] build(GenerateReportDomainRequest request, String userId) throws IOException {
        if (!request.isUseAi()) {
            return pdfBuilder.buildReport(request, dataLoader.load(request, userId));
        }
        requireCycleForAi(request);
        Optional<AiReportResponseDTO> aiData = synthesisPort.synthesize(request, userId);
        if (aiData.isEmpty()) {
            log.warn("Síntese da IA indisponível; gerando relatório sem ela. farmId={}, cycleId={}",
                    request.getFarmId(), request.getCycleId());
            return pdfBuilder.buildReport(request, dataLoader.load(request, userId));
        }
        return pdfBuilder.buildAiReport(request, dataLoader.load(request, userId), aiData.get());
    }

    /**
     * A síntese da IA consulta os dados pela safra, e o PDF com IA exige o ciclo. Sem safra o pedido
     * falharia depois de pagar a chamada da IA, e repetir cobraria de novo: recusa antes. O relatório sem
     * IA aceita talhão sem safra e continua disponível.
     */
    static void requireCycleForAi(GenerateReportDomainRequest request) {
        if (request.isUseAi() && request.getCycleId() == null) {
            throw new IllegalArgumentException(
                    "O relatório com inteligência artificial exige uma safra. Escolha a safra ou desmarque a opção.");
        }
    }
}
