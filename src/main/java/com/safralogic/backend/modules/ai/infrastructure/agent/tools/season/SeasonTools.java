package com.safralogic.backend.modules.ai.infrastructure.agent.tools.season;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.cycle.application.facade.FieldSeasonResultReader;
import com.safralogic.backend.modules.cycle.domain.dto.CycleSeasonResult;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.cycle.domain.enums.CycleStatus;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * Resultado da safra pelo chat. Só leitura: os números vêm calculados da fachada do ciclo (nenhuma conta
 * no modelo) e o texto sai direto ao usuário ({@code returnDirect}), sem o modelo reescrever valores.
 */
@Component
@RequiredArgsConstructor
public class SeasonTools {

    private final FieldNameResolver fieldNameResolver;
    private final FieldSeasonResultReader seasonReader;
    private final SeasonResultFormatter formatter;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = """
            Shows the economic result of a crop season (safra) of a field (talhão): total cost, cost per hectare,
            bags harvested, productivity, revenue, profit, profitability and break-even, already calculated by the
            server, plus what is still missing to close the account (e.g. operations without cost).
            Use when the user asks about the result, cost, profit or productivity of a season or field:
            "qual o resultado da safra do talhão 1", "quanto gastei no talhão X", "deu lucro?".
            Pass the field name (omit it when the person did not say; the tool shows their fields as buttons); pass seasonName only when the user already picked one season.
            If the field has more than one season, the options are shown to the user as buttons.
            The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String getSeasonResult(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(required = false, description = "The name of the season, only when the user chose one of several.") String seasonName,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        // returnDirect manda a mensagem da exceção crua ao chat: qualquer falha vira uma frase segura.
        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.GET_SEASON_RESULT,
                    call -> read(call, requestId, userId, fieldName, seasonName));
        } catch (Exception e) {
            return UserFacingError.of("Erro ao consultar o resultado da safra", e);
        }
    }

    private String read(ToolCalls.Call call, String requestId, String userId, String fieldName,
            String seasonName) {
        FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
        if (!resolution.found()) {
            // returnDirect: o texto vai ao usuário, então ele diz o que fazer, em vez do recado ao modelo.
            Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                    resolution.message(), label -> "Mostrar o resultado da safra " + Choices.ref("do talhão", label));
            // O nome digitado vem do modelo: entra como texto puro, nunca como Markdown (link, título, lista).
            return resolution.candidates().isEmpty() ? SeasonResultFormatter.plain(resolution.message())
                    : "Qual talhão você quer? Escolha uma das opções.";
        }
        Field field = resolution.field();
        // O rótulo leva a fazenda: o clique volta com o texto que o resolvedor aceita para este talhão.
        String fieldLabel = fieldNameResolver.labelOf(userId, field);

        // A fachada confere o dono do talhão em cada leitura.
        List<Cycle> seasons = seasonReader.listCyclesByField(field.getId(), userId);
        if (seasons.isEmpty()) {
            String name = SeasonResultFormatter.plain(field.getIdentification());
            return NameRefs.named("O talhão", name) + " ainda não tem safra. Para começar uma, peça: \"Inicie a safra "
                    + NameRefs.named("do talhão", name) + "\".";
        }
        List<String> seasonLabels = NameRefs.labelList(seasons, Cycle::getName, Cycle::getId, SEASON_DETAILS);
        List<Cycle> chosen = choose(seasons, seasonLabels, seasonName);
        if (chosen.size() != 1) {
            List<Choice> options = new ArrayList<>();
            for (int i = 0; i < seasons.size(); i++) {
                // O título é a safra; a situação vai de detalhe. O talhão fica só no pedido que o clique envia.
                // A posição entre nomes iguais vai só no pedido: na tela, o número ao lado já é a posição.
                options.add(new Choice(NameRefs.withoutPosition(seasonLabels.get(i)),
                        "Resultado da safra " + seasonLabels.get(i) + " " + NameRefs.named("do talhão", fieldLabel),
                        situation(seasons.get(i))));
            }
            toolCallEventBus.emitChoices(requestId, options);
            return NameRefs.named("O talhão", SeasonResultFormatter.plain(field.getIdentification())) + " tem " + seasons.size()
                    + " safras. Qual você quer ver?";
        }

        CycleSeasonResult found = seasonReader.findResult(chosen.get(0).getId(), userId);
        String base = "/talhoes/" + field.getId();
        return formatter.format(field.getIdentification(), found.cycle(), found.result(),
                base + "?aba=operacoes", base + "?aba=safras");
    }

    /** O que diferencia duas safras de mesmo nome: a data de início. */
    private static final List<Function<Cycle, String>> SEASON_DETAILS = List.of(
            season -> season.getStartDate() == null ? ""
                    : "iniciada em " + season.getStartDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));

    /**
     * A única safra do talhão; ou a que a pessoa nomeou: o rótulo único de uma opção vale mais que o nome
     * exato, que vale mais que parte do nome.
     */
    private static List<Cycle> choose(List<Cycle> seasons, List<String> labels, String seasonName) {
        if (seasonName == null || seasonName.isBlank()) {
            return seasons.size() == 1 ? seasons : List.of();
        }
        // Sem acento e sem maiúscula: o modelo escreve "Safra Verao" e a safra é "Safra Verão".
        String needle = NameRefs.fold(seasonName);
        for (int i = 0; i < seasons.size(); i++) {
            if (NameRefs.fold(labels.get(i)).equals(needle)) {
                return List.of(seasons.get(i));
            }
        }
        List<Cycle> exact = seasons.stream()
                .filter(season -> season.getName() != null && NameRefs.fold(season.getName()).equals(needle))
                .toList();
        if (!exact.isEmpty()) {
            return exact;
        }
        return seasons.stream()
                .filter(season -> season.getName() != null && NameRefs.fold(season.getName()).contains(needle))
                .toList();
    }

    private static String situation(Cycle season) {
        return season.getStatus() == CycleStatus.COMPLETED ? "Encerrada" : "Em andamento";
    }
}
