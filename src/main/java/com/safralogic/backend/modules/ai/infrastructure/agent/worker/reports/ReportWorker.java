package com.safralogic.backend.modules.ai.infrastructure.agent.worker.reports;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.reports.domain.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.domain.dto.GenerateReportDomainRequest;
import com.safralogic.backend.modules.reports.domain.port.ReportSynthesisPort;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class ReportWorker implements ReportSynthesisPort {

    private final ChatClient reportAgent;

    public ReportWorker(@Qualifier("reportAgent") ChatClient reportAgent) {
        this.reportAgent = reportAgent;
    }

    /**
     * Devolve a síntese da IA, ou vazio quando ela não pôde ser produzida.
     *
     * O vazio é deliberado: antes, a falha virava um DTO com
     * "Erro ao gerar resumo automático: <exceção>" no farmSummary, e esse texto
     * era IMPRESSO no PDF entregue ao produtor. Sinalizar a ausência deixa quem
     * chama decidir — hoje, cair para o relatório sem IA.
     */
    @Override
    public Optional<AiReportResponseDTO> synthesize(GenerateReportDomainRequest request, String userId) {
        String userMessage = String.format(
                "Gere um relatório para a fazenda ID %d, talhões %s e ciclo ID %d. Use as ferramentas para buscar os dados primeiro.",
                request.getFarmId(), request.getFieldIds().toString(), request.getCycleId())
                + periodInstruction(request);

        try {
            // .entity() gera as instruções de formato a partir do schema da classe
            // e converte a resposta. Substitui o par "pedir JSON no prompt +
            // objectMapper.readValue na mão", que não impunha nada: o modelo
            // respondia prosa e o parse estourava.
            return Optional.ofNullable(reportAgent.prompt()
                    .user(userMessage)
                    .toolContext(ExtractUtils.toolContext(UUID.randomUUID().toString(), userId))
                    .call()
                    .entity(AiReportResponseDTO.class));
        } catch (Exception e) {
            log.error("Erro ao sintetizar relatório com IA: {}", e.getMessage(), e);
            return Optional.empty();
        }
    }

    /** O pedido recorta por data; o modelo precisa saber, ou a síntese cobriria a safra inteira. */
    private static String periodInstruction(GenerateReportDomainRequest request) {
        LocalDate start = request.getPeriodStart();
        LocalDate end = request.getPeriodEnd();
        if (start == null && end == null) {
            return "";
        }
        DateTimeFormatter format = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        String from = start == null ? "o início" : start.format(format);
        String to = end == null ? "hoje" : end.format(format);
        return " Considere apenas o que aconteceu no período de " + from + " até " + to + ".";
    }
}
