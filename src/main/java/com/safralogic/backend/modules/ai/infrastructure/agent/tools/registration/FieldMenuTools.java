package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;

import lombok.RequiredArgsConstructor;

/**
 * O menu do talhão no chat, o espelho do {@link FarmMenuTools}: sem o talhão, os talhões viram botões; com ele, o que
 * dá para ver nele vira botões. Cada botão manda o pedido inteiro com o rótulo que o {@link FieldNameResolver} aceita
 * de volta ("Talhão 1, fazenda Esperança" quando o nome se repete), então o clique acha aquele talhão e não volta à
 * mesma lista. Só lê: nada é gravado aqui.
 */
@Component
@RequiredArgsConstructor
public class FieldMenuTools {

    /** O que se oferece num talhão: o rótulo do botão e o começo do pedido que ele manda. */
    record MenuItem(String label, String request) {
    }

    static final List<MenuItem> MENU = List.of(
            new MenuItem("Operações", "Liste as operações"),
            new MenuItem("Histórico de cálculos", "Mostrar o histórico de cálculos"),
            new MenuItem("Safras", "Liste as safras"),
            new MenuItem("Visitas técnicas", "Liste as visitas técnicas"),
            new MenuItem("Laudos de solo", "Liste os laudos de solo"),
            new MenuItem("Janela de plantio", "Qual a janela de plantio do ZARC"));

    private final FieldNameResolver fieldNameResolver;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = """
            Shows the field menu as buttons, so the person picks by clicking instead of typing names.
            Use when the person wants to see or do something about a field (talhão) without saying exactly what:
            "o que posso ver no talhão 01", "quero ver algo do talhão Norte", "menu do talhão". Without the field
            name, it shows the person's fields as buttons; with one field, it shows what can be seen there
            (operations, calculation history, seasons, visits, soil reports, planting window) as buttons.
            Pass the field name only when the person said it; otherwise call without it.
            The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String showFieldMenu(
            @ToolParam(required = false, description = "The field name, only if the person said it, e.g. 'Talhão 01'.") String fieldName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // returnDirect manda a mensagem da exceção crua ao chat: qualquer falha vira uma frase segura.
        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.SHOW_FIELD_MENU, call -> {
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
                if (!resolution.found()) {
                    if (resolution.candidates().isEmpty()) {
                        return SeasonResultFormatter.plain(NameRefs.isMissing(fieldName)
                                ? resolution.message() + " Cadastre o talhão pela tela da fazenda ou escreva: "
                                        + "\"Cadastre o talhão Norte de 12 hectares na fazenda Esperança\"."
                                : resolution.message());
                    }
                    toolCallEventBus.emitChoices(requestId, resolution.candidates().stream()
                            .map(label -> new Choice(NameRefs.withoutPosition(label), Choices.normalized(
                                    "O que posso ver " + Choices.ref("no talhão", label) + "?")))
                            .toList());
                    return "Qual talhão você quer? Escolha uma das opções.";
                }
                String label = fieldNameResolver.labelOf(userId, resolution.field());
                toolCallEventBus.emitChoices(requestId, MENU.stream()
                        .map(item -> new Choice(item.label(),
                                Choices.normalized(item.request() + " " + Choices.ref("do talhão", label))))
                        .toList());
                return SeasonResultFormatter.plain("O que você quer ver no talhão " + NameRefs.withoutPosition(label)
                        + "? Escolha uma das opções.");
            });
        } catch (Exception e) {
            return SeasonResultFormatter.plain(UserFacingError.of("Erro ao abrir o menu do talhão", e));
        }
    }
}
