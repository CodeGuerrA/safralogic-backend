package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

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
import com.safralogic.backend.modules.zarc.application.facade.PlantingWindowReader;

import lombok.RequiredArgsConstructor;

/**
 * A janela de plantio inteira do ZARC de um talhão pelo chat ("quando posso plantar?"). Só leitura: os períodos e o
 * risco vêm calculados do módulo do ZARC (perfil salvo, solo do laudo e município da fazenda), o dono vem do contexto
 * do servidor e o texto vai direto à pessoa ({@code returnDirect}), sem o modelo reescrever número.
 */
@Component
@RequiredArgsConstructor
public class PlantingWindowTools {

    private final FieldNameResolver fieldNameResolver;
    private final PlantingWindowReader windowReader;
    private final SoilCalculationFormatter formatter;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = """
            Shows the whole planting window of the ZARC (zoneamento agrícola de risco climático) of a field (talhão):
            the periods of the year in which planting is indicated and the loss risk (20%, 30% or 40%) of each one,
            per cultivar cycle group, for the field's crop, municipality and soil. Already calculated by the server.
            Use when the user asks WHEN to plant, not whether one date is good: "quando posso plantar soja no talhão 1?",
            "qual a janela de plantio do talhão Norte". To check one specific date use evaluatePlantingDate instead.
            Pass the field name (omit it when the person did not say; the tool shows their fields as buttons).
            The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String getPlantingWindow(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // returnDirect manda a mensagem da exceção crua ao chat: qualquer falha vira uma frase segura.
        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.GET_PLANTING_WINDOW, call -> {
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
                if (!resolution.found()) {
                    Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                            resolution.message(),
                            label -> "Mostrar a janela de plantio " + Choices.ref("do talhão", label));
                    // O nome digitado vem do modelo: entra como texto puro, nunca como Markdown.
                    return resolution.candidates().isEmpty() ? SeasonResultFormatter.plain(resolution.message())
                            : "Qual talhão você quer? Escolha uma das opções.";
                }
                Field field = resolution.field();
                // A fachada do ZARC confere o dono do talhão em cada leitura.
                return formatter.plantingWindow(field.getIdentification(), windowReader.summarize(field.getId(), userId));
            });
        } catch (Exception e) {
            return SeasonResultFormatter.plain(UserFacingError.of("Erro ao consultar a janela de plantio", e));
        }
    }
}
