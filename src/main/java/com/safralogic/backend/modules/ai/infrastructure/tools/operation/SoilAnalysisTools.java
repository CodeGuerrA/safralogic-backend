package com.safralogic.backend.modules.ai.infrastructure.tools.operation;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.execution.ToolCallResultConverter;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.worker.core.OcrWorker;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.port.CycleFindPort;
import com.safralogic.backend.modules.field.application.service.FindFieldService;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.service.FindSoilAnalysisService;
import com.safralogic.backend.modules.soilanalysis.application.service.GetSoilAnalysisPdfService;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;
import com.safralogic.backend.modules.soilanalysis.domain.port.SoilAnalysisListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisTools {

    private final FieldNameResolver fieldNameResolver;
    private final CycleFindPort cycleFindPort;
    private final SoilAnalysisListPort soilAnalysisListPort;
    private final FindSoilAnalysisService findSoilAnalysisService;
    private final FindFieldService findFieldService;
    private final GetSoilAnalysisPdfService getPdfService;
    private final OcrWorker ocrWorker;
    private final ToolCallEventBus toolCallEventBus;

    // Ferramenta para meu agente listar as análises de solo do talhão.
    @Tool(description = """
            Lists all soil analyses (análises de solo) stored for a specific field (talhão),
            based on the field's active crop cycle.
            Use when the user asks about soil analyses for a field:
            "quais são as análises de solo do talhão 01", "tem análise de solo no talhão X?",
            "análises do ciclo ativo do talhão Y".
            The fieldIdentification is the field name/label, e.g. "Talhão 01", "T-01", "Bloco A".
            Returns a list with analysis IDs, file names, and upload dates.
            """)
    public String listSoilAnalysesByField(String fieldIdentification, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listSoilAnalysesByField\"}");

        try {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldIdentification);
            if (!resolution.found()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listSoilAnalysesByField\"}");
                return resolution.message();
            }
            Field field = resolution.field();

            Cycle activeCycle = cycleFindPort.findActiveByFieldId(field.getId()).orElse(null);
            if (activeCycle == null) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listSoilAnalysesByField\"}");
                return "Talhão '" + field.getIdentification() + "' não possui ciclo ativo no momento.";
            }

            List<SoilAnalysis> analyses = soilAnalysisListPort.listByCycle(activeCycle.getId());

            if (analyses.isEmpty()) {
                toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listSoilAnalysesByField\"}");
                return "Nenhuma análise de solo encontrada para o talhão '" + field.getIdentification()
                        + "' no ciclo '" + activeCycle.getName() + "'.";
            }

            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
            StringBuilder sb = new StringBuilder();

            sb.append("## Análises de Solo — ").append(field.getIdentification()).append("\n\n");
            sb.append("**Ciclo Ativo:** ").append(activeCycle.getName()).append("  \n");
            sb.append("**Total de análises:** ").append(analyses.size()).append("\n\n");
            sb.append("| # | Arquivo | Enviado em | ID interno |\n");
            sb.append("|---|---------|-----------|------------|\n");

            for (int i = 0; i < analyses.size(); i++) {
                SoilAnalysis a = analyses.get(i);
                sb.append("| ").append(i + 1)
                        .append(" | ").append(a.getFileName())
                        .append(" | ").append(a.getCreatedAt().format(fmt))
                        .append(" | INTERNAL_ID=").append(a.getId())
                        .append(" |\n");
            }

            sb.append("\n> 💡 Para extrair os dados de uma análise, informe o número (#) dela.\n");

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listSoilAnalysesByField\"}");
            return sb.toString().trim();

        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listSoilAnalysesByField\"}");
            throw e;
        }
    }

    // Ferramenta para meu agente extrair os dados da análise de solo.
    @Tool(description = """
            Extracts and normalizes all data from a soil analysis PDF stored in the system.
            Use when the user asks to extract, read, or process a specific soil analysis by its ID.
            Examples: "extraia os dados da análise 42", "pegue o PDF da análise X e mostre os dados",
            "extraia essa análise", "quero ver os resultados da análise ID Y".
            The analysisId must be a valid numeric ID returned by listSoilAnalysesByField.
            Returns the full formatted analysis tables (macronutrients, micronutrients, pH, texture, etc.).
            """, returnDirect = true, resultConverter = PlainTextResultConverter.class)
    public String extractSoilAnalysisData(Long analysisId, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"extractSoilAnalysisData\"}");

        try {
            SoilAnalysis analysis = findSoilAnalysisService.execute(analysisId);
            findFieldService.execute(analysis.getFieldId(), userId);

            InputStream pdfStream = getPdfService.execute(analysis.getObjectKey());
            byte[] pdfBytes;
            try {
                pdfBytes = pdfStream.readAllBytes();
            } catch (IOException e) {
                throw new RuntimeException("Erro ao ler PDF da análise id=" + analysisId + ": " + e.getMessage(), e);
            }
            String base64 = Base64.getEncoder().encodeToString(pdfBytes);

            String result = ocrWorker
                    .extractTextStream(base64, "application/pdf", "Extraia todos os dados desta análise de solo.")
                    .collect(Collectors.joining())
                    .block();

            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"extractSoilAnalysisData\"}");
            return result != null ? result : "Não foi possível extrair os dados da análise.";

        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"extractSoilAnalysisData\"}");
            throw e;
        }
    }

    /**
     * Com returnDirect o resultado vai direto ao usuário; o conversor padrão do Spring AI codificaria
     * a String como JSON (aspas e \n escapados). Aqui o texto Markdown segue como está.
     */
    public static class PlainTextResultConverter implements ToolCallResultConverter {
        @Override
        public String convert(Object result, Type returnType) {
            return result == null ? "" : result.toString();
        }
    }
}
