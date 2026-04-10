package com.safralogic.backend.modules.ai.application.worker.reports;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.safralogic.backend.modules.reports.api.dto.AiReportResponseDTO;
import com.safralogic.backend.modules.reports.api.dto.ReportRequestDTO;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class ReportWorker {

    private final ChatClient reportAgent;
    private final ObjectMapper objectMapper;

    public ReportWorker(@Qualifier("reportAgent") ChatClient reportAgent, ObjectMapper objectMapper) {
        this.reportAgent = reportAgent;
        this.objectMapper = objectMapper;
    }

    public AiReportResponseDTO generateSynthesizedReport(ReportRequestDTO request, String userId) {
        String userMessage = String.format(
                "Gere um relatório para a fazenda ID %d, talhões %s e ciclo ID %d. O usuário autenticado é %s. Use as ferramentas para buscar os dados primeiro.",
                request.getFarmId(), request.getFieldIds().toString(), request.getCycleId(), userId);

        try {
            String jsonResponse = reportAgent.prompt()
                    .user(userMessage)
                    .call()
                    .content();

            // Limpa possíveis marcações de markdown do JSON se o modelo as incluir
            String cleanedJson = jsonResponse.replaceAll("```json", "").replaceAll("```", "").trim();

            return objectMapper.readValue(cleanedJson, AiReportResponseDTO.class);
        } catch (Exception e) {
            log.error("Erro ao sintetizar relatório com IA: {}", e.getMessage(), e);
            return AiReportResponseDTO.builder()
                    .farmSummary("Erro ao gerar resumo automático: " + e.getMessage())
                    .build();
        }
    }
}
