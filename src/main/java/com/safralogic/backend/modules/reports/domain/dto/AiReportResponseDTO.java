package com.safralogic.backend.modules.reports.domain.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiReportResponseDTO {
    private String farmSummary;
    private String cycleAnalysis;
    private String operationInsights;
    private String visitHighlights;
    private String recommendations;
    private List<String> imagePaths;

    // Dados de rodapé ou metadados
    private String generatedAt;
}
