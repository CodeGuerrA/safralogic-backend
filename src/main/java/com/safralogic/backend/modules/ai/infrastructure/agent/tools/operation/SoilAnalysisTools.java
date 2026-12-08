package com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.execution.ToolCallResultConverter;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.agent.worker.core.OcrWorker;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.application.facade.ActiveCycleLookup;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.soilanalysis.application.facade.SoilAnalysisModuleFacade;
import com.safralogic.backend.modules.soilanalysis.domain.entity.SoilAnalysis;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SoilAnalysisTools {

    private final FieldNameResolver fieldNameResolver;
    private final ActiveCycleLookup activeCycleLookup;
    private final SoilAnalysisModuleFacade soilAnalysisFacade;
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
            Returns a list with analysis IDs, file names, and upload dates; the analyses are also shown to the user as
            buttons. A calculation from an analysis (calagem, gessagem, adubação, interpretação) is NOT done here.
            """)
    public String listSoilAnalysesByField(
            @ToolParam(required = false, description = "The field name/label. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldIdentification,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // Campo ou ciclo ausente e lista vazia terminam em tool_done: a ferramenta respondeu, só não havia o que listar.
        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_SOIL_ANALYSES, call -> {
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldIdentification);
            if (!resolution.found()) {
                // Sem talhão achado ou sem o nome: as opções saem como botões, e o pedido volta inteiro no clique.
                return resolution.candidates().isEmpty() ? resolution.message()
                        : Choices.offerFields(toolCallEventBus, requestId, call, fieldIdentification,
                                resolution.candidates(), resolution.message(),
                                label -> "Listar as análises de solo " + Choices.ref("do talhão", label));
            }
            Field field = resolution.field();

            Cycle activeCycle = activeCycleLookup.findActiveCycle(field.getId(), userId).orElse(null);
            // Talhão achado e nada a listar: a frase diz o que falta e o próximo passo, nunca a escolha de novo.
            if (activeCycle == null) {
                return NameRefs.named("O talhão", field.getIdentification())
                        + " não tem safra em andamento, e o laudo de solo fica "
                        + "na safra. Para começar uma, peça: \"Inicie a safra " + NameRefs.named("do talhão", field.getIdentification())
                        + "\".";
            }

            List<SoilAnalysis> analyses = soilAnalysisFacade.listByCycle(activeCycle.getId(), Pageable.unpaged(), userId).getContent();

            if (analyses.isEmpty()) {
                return NameRefs.named("O talhão", field.getIdentification())
                        + " ainda não tem análise de solo na safra "
                        + activeCycle.getName() + ". Para cadastrar, envie o laudo pelo talhão.";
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

            sb.append("\n> Para extrair os dados de uma análise, escolha nos botões ou informe o número (#) dela.\n");

            // O quadro de botões: cada laudo com o pedido inteiro; a data e a hora do envio separam nomes iguais.
            DateTimeFormatter sent = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
            String label = fieldNameResolver.labelOf(userId, field);
            String fieldLabel = NameRefs.isMissing(label) ? field.getIdentification() : label;
            // Mesmo nome no mesmo minuto: só a posição na tabela (a coluna #) separa os dois botões.
            List<String> reports = analyses.stream().map(a -> {
                String when = a.getCreatedAt() == null ? null : a.getCreatedAt().format(sent);
                return when == null ? a.getFileName() : a.getFileName() + ", enviado em " + when;
            }).toList();
            List<Choice> choices = new ArrayList<>();
            for (int i = 0; i < analyses.size(); i++) {
                SoilAnalysis a = analyses.get(i);
                String when = a.getCreatedAt() == null ? null : a.getCreatedAt().format(sent);
                boolean repeated = Collections.frequency(reports, reports.get(i)) > 1;
                String place = repeated ? ", nº " + (i + 1) + " da lista" : "";
                String detail = when == null ? (repeated ? "Nº " + (i + 1) + " da lista" : null)
                        : "Enviado em " + when + place;
                choices.add(new Choice(a.getFileName(),
                        Choices.normalized("Extrair a análise " + Choices.quote(reports.get(i) + place) + " "
                                + Choices.ref("do talhão", fieldLabel)),
                        detail));
            }
            toolCallEventBus.emitChoices(requestId, choices);

            return sb.toString().trim();
        });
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

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.EXTRACT_SOIL_ANALYSIS, () -> {
            // A posse do laudo (dono do talhão) é conferida pela facade do módulo, a mesma regra da API.
            SoilAnalysis analysis = soilAnalysisFacade.findById(analysisId, userId);

            InputStream pdfStream = soilAnalysisFacade.getPdf(analysis.getObjectKey(), userId);
            byte[] pdfBytes;
            try {
                pdfBytes = pdfStream.readAllBytes();
            } catch (IOException e) {
                throw new RuntimeException("Erro ao ler PDF da análise id=" + analysisId + ": " + e.getMessage(), e);
            }
            String base64 = Base64.getEncoder().encodeToString(pdfBytes);

            String result = ocrWorker
                    // Com o talhão, a redação cobre também o nome do produtor e da fazenda antes do modelo (LGPD).
                    .extractTextStream(base64, "application/pdf", analysis.getFieldId(), userId)
                    .collect(Collectors.joining())
                    .block();

            return result != null ? result : "Não foi possível extrair os dados da análise.";
        });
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
