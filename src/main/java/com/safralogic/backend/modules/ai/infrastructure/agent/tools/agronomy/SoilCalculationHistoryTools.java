package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationHistoryReader;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationFormatter;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * O histórico de cálculos gravados de um talhão pelo chat ("o que já calculei no talhão 1?"). Só leitura: o módulo
 * de cálculos confere o dono, e o texto vai direto à pessoa ({@code returnDirect}), sem o modelo reescrever número.
 */
@Component
@RequiredArgsConstructor
public class SoilCalculationHistoryTools {

    /** Quantos cálculos recentes se mostram; o histórico inteiro está na ficha do talhão. */
    static final int HISTORY_SHOWN = 10;

    private final FieldNameResolver fieldNameResolver;
    private final SoilCalculationHistoryReader historyReader;
    private final SoilCalculationFormatter formatter;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = """
            Shows the history of the calculations already saved for a field (talhão): the 10 most recent, newest first,
            with the method, the date, where the soil values came from and the saved result.
            Use when the user asks what was already calculated: "o que já calculei no talhão 1", "histórico de cálculos
            do talhão Norte", "qual foi a última calagem do talhão 2".
            It does NOT calculate anything new: to calculate use the calculation tools.
            Pass the field name (omit it when the person did not say; the tool shows their fields as buttons).
            The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String listSoilCalculationHistory(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // returnDirect manda a mensagem da exceção crua ao chat: qualquer falha vira uma frase segura.
        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_SOIL_CALCULATIONS, call -> {
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
                if (!resolution.found()) {
                    Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                            resolution.message(),
                            label -> "Mostrar o histórico de cálculos " + Choices.ref("do talhão", label));
                    return resolution.candidates().isEmpty() ? SeasonResultFormatter.plain(resolution.message())
                            : "Qual talhão você quer? Escolha uma das opções.";
                }
                Field field = resolution.field();
                return formatter.calculationHistory(field.getIdentification(),
                        historyReader.recentHistory(field.getId(), userId, HISTORY_SHOWN));
            });
        } catch (Exception e) {
            return SeasonResultFormatter.plain(UserFacingError.of("Erro ao consultar o histórico de cálculos", e));
        }
    }
}
