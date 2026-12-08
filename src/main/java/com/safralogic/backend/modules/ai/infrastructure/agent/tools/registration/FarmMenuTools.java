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
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;

import lombok.RequiredArgsConstructor;

/**
 * O menu da fazenda no chat, tudo por clique: sem a fazenda, as fazendas viram botões; com ela, o que dá para ver
 * ou fazer nela vira botões. Cada botão manda o pedido inteiro, que o roteador leva ao especialista certo. Só lê:
 * nada é gravado aqui.
 */
@Component
@RequiredArgsConstructor
public class FarmMenuTools {

    /**
     * O que se oferece numa fazenda: o rótulo do botão e o começo do pedido que ele manda. O que depende de um talhão
     * ({@code perField}) pede a escolha do talhão daquela fazenda, em botões, pelo {@link FieldMenuTools}: sem isso, o
     * especialista perguntava o talhão em texto.
     */
    record MenuItem(String label, String request, boolean perField) {

        MenuItem(String label, String request) {
            this(label, request, false);
        }
    }

    static final List<MenuItem> MENU = List.of(
            new MenuItem("Talhões", "Liste os talhões"),
            new MenuItem("Histórico de cálculos", null, true),
            new MenuItem("Operações", null, true),
            new MenuItem("Safras", "Liste as safras"),
            new MenuItem("Visitas técnicas", "Liste as visitas técnicas"),
            new MenuItem("Previsão do tempo", "Previsão do tempo"));

    private final FarmNameResolver farmNameResolver;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = """
            Shows the farm menu as buttons, so the person picks by clicking instead of typing names.
            Use when the person wants to see or do something about a farm (fazenda) without saying exactly what or
            which farm: "quero ver um histórico", "o que posso ver na fazenda Boa Vista", "quero ver algo da minha
            fazenda", "menu da fazenda". Without the farm name, it shows the person's farms as buttons; with one farm,
            it shows what can be seen or done there (fields, calculation history, operations, seasons, visits,
            weather) as buttons.
            Pass the farm name only when the person said it; otherwise call without it.
            The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String showFarmMenu(
            @ToolParam(required = false, description = "The farm name, only if the person said it, e.g. 'Fazenda Boa Vista'.") String farmName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // returnDirect manda a mensagem da exceção crua ao chat: qualquer falha vira uma frase segura.
        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.SHOW_FARM_MENU, call -> {
                FarmNameResolver.Resolution resolution = farmNameResolver.resolve(userId, farmName);
                if (!resolution.found()) {
                    if (resolution.candidates().isEmpty()) {
                        return SeasonResultFormatter.plain(resolution.message()
                                + " Para cadastrar, escreva: \"Cadastre a fazenda Esperança em Sorriso, MT\".");
                    }
                    toolCallEventBus.emitChoices(requestId, resolution.candidates().stream()
                            .map(label -> new Choice(label, Choices.normalized(
                                    "O que posso ver " + Choices.ref("na fazenda", label) + "?")))
                            .toList());
                    return "Qual fazenda você quer? Escolha uma das opções.";
                }
                String farm = resolution.farm().getName().strip();
                toolCallEventBus.emitChoices(requestId, MENU.stream()
                        .map(item -> new Choice(item.label(), Choices.normalized(item.perField()
                                ? "Escolha o talhão " + Choices.ref("da fazenda", farm) + " para: " + item.label()
                                : item.request() + " " + Choices.ref("da fazenda", farm))))
                        .toList());
                return SeasonResultFormatter.plain("O que você quer ver " + NameRefs.named("na fazenda", farm)
                        + "? Escolha uma das opções.");
            });
        } catch (Exception e) {
            return SeasonResultFormatter.plain(UserFacingError.of("Erro ao abrir o menu da fazenda", e));
        }
    }
}
