package com.safralogic.backend.modules.ai.infrastructure.agent.tools.agronomy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.IntStream;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.agrocalculator.application.exception.SoilChoiceRequiredException;
import com.safralogic.backend.modules.agrocalculator.application.facade.SoilCalculationReader;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceOption;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilChoiceToken;
import com.safralogic.backend.modules.agrocalculator.domain.dto.SoilSelection;
import com.safralogic.backend.modules.agrocalculator.domain.enums.AgronomicMethod;
import com.safralogic.backend.modules.agrocalculator.domain.enums.LimingMethodLabel;
import com.safralogic.backend.modules.agrocalculator.domain.enums.SoilChoicePhase;
import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Choice;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.SoilAnalysisTools;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.season.SeasonResultFormatter;
import com.safralogic.backend.modules.ai.infrastructure.agent.worker.soilcalculation.SoilCalculationFormatter;
import com.safralogic.backend.modules.field.domain.entity.Field;
import com.safralogic.backend.modules.zarc.application.facade.PlantingEvaluator;

import lombok.RequiredArgsConstructor;

/**
 * Cálculos agronômicos do talhão pelo chat. Só leitura: as contas saem das calculadoras do servidor a partir do
 * laudo do talhão (nenhuma no modelo), o dono vem do JWT e o texto vai direto ao usuário ({@code returnDirect}),
 * sem o modelo reescrever número. As fases são as da calculadora da tela: faltando o laudo, a camada ou o método,
 * a ferramenta mostra a lista em botões em vez da conta, e o modelo não tem como pular a escolha.
 */
@Component
@RequiredArgsConstructor
public class SoilCalculationTools {

    /**
     * As fases da calculadora, iguais nas quatro contas que partem do laudo. Cada pedido novo começa do laudo: a
     * escolha de uma conta não passa para a próxima (o {@link SoilChoiceGuard} confere no servidor).
     */
    private static final String CHOICE_PHASES = """
            Phases, as in the system's calculator: the person ALWAYS chooses the soil report (laudo), then the layer
            when there is more than one. Call first without report and layer; the server answers with the question and
            buttons, and the chat numbers the buttons 1, 2, 3 in order. When the person picks, call again with the
            same field and pass the choice in report (and layer) exactly as the person said or clicked; when the
            person answers with a number, pass that number as it is, never translate it into a name.
            Every NEW calculation request starts again from the phases: call without report, layer and method, even
            when the person chose them for an earlier calculation in this conversation. Pass a choice only when the
            person gives it in the current message or is answering the question the tool just asked.
            Never pick for the person.
            """;

    private final FieldNameResolver fieldNameResolver;
    private final SoilCalculationReader calculations;
    private final PlantingEvaluator plantingEvaluator;
    private final SoilCalculationFormatter formatter;
    private final ToolCallEventBus toolCallEventBus;
    private final SoilChoiceGuard choiceGuard;

    @Tool(description = """
            Shows the fertility classes (low, medium, high...) of the soil of a field (talhão), read from the chosen
            soil analysis report, using the manual of the farm's region. Already calculated by the server.
            Use when the user asks how the soil of a field is: "como está o solo do talhão 1", "interprete o laudo".
            Pass the field name. The answer goes straight to the user: do not rewrite it.
            """ + CHOICE_PHASES, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String interpretSoilLayer(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(required = false, description = "The soil report the person chose from the buttons: its number or its text, as said or clicked. Omit until the person chooses.") String report,
            @ToolParam(required = false, description = "The layer or sample the person chose from the buttons: its number or its text. Omit until the person chooses.") String layer,
            ToolContext toolContext) {
        SoilSelection selection = new SoilSelection(report, layer);
        return run(AssistantTool.INTERPRET_SOIL_LAYER, "Erro ao interpretar o solo", fieldName, toolContext,
                new Request("Interpretar o solo", selection),
                (field, userId, chosen) -> formatter.interpretation(field.getIdentification(),
                        calculations.interpret(field.getId(), chosen, userId)));
    }

    @Tool(description = """
            Calculates the fertilization (NPK doses in kg/ha) of a field (talhão) for an expected yield, from the
            chosen soil analysis report and the crop registered in the field, using the manual of the farm's
            region. Already calculated by the server: never calculate doses yourself.
            Use when the user asks for the fertilization: "adubação para 60 sacas por hectare no talhão 1".
            Pass the field name, the expected yield exactly as the user said it and its unit: sc/ha (bags per hectare,
            the default) or t/ha (tons per hectare). NEVER convert between the units: the server does it. If the user
            did not say the expected yield, ask for it in pt-BR before calling. The answer goes straight to the user:
            do not rewrite it.
            """ + CHOICE_PHASES, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String recommendFertilization(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(description = "The expected yield as the user said it, in the unit given next, e.g. 60.") BigDecimal expectedYield,
            @ToolParam(required = false, description = "The unit of the expected yield: sc/ha (bags per hectare, the default) or t/ha (tons per hectare).") String unit,
            @ToolParam(required = false, description = "The soil report the person chose from the buttons: its number or its text, as said or clicked. Omit until the person chooses.") String report,
            @ToolParam(required = false, description = "The layer or sample the person chose from the buttons: its number or its text. Omit until the person chooses.") String layer,
            ToolContext toolContext) {
        YieldUnit yieldUnit = YieldUnit.of(unit);
        if (yieldUnit == null) {
            return "Não conheço essa unidade de produtividade. Diga em sacas por hectare (sc/ha) ou em toneladas por "
                    + "hectare (t/ha).";
        }
        SoilSelection selection = new SoilSelection(report, layer);
        String action = "Calcular a adubação para " + (expectedYield == null ? "" : expectedYield.toPlainString())
                + (yieldUnit == YieldUnit.TONS_PER_HECTARE ? " t/ha" : " sc/ha");
        return run(AssistantTool.RECOMMEND_FERTILIZATION, "Erro ao calcular a adubação", fieldName, toolContext,
                new Request(action, selection),
                (field, userId, chosen) -> formatter.fertilization(field.getIdentification(),
                        yieldUnit == YieldUnit.TONS_PER_HECTARE
                                ? calculations.recommendFertilizationInTons(field.getId(), expectedYield, chosen,
                                        userId)
                                : calculations.recommendFertilization(field.getId(), expectedYield, chosen,
                                        userId)));
    }

    @Tool(description = """
            Calculates the liming requirement (calagem, limestone in t/ha and total) of a field (talhão) from the
            chosen soil analysis report and the crop registered in the field. Already calculated by the server: never
            calculate doses yourself. Use when the user asks about lime: "quanto de calcário no talhão 2", "calagem".
            Pass the field name; pass method only when the user asked for one or chose it from the buttons of methods
            (as said or clicked, the number the person typed, or BASE_SATURATION, SMP or ALUMINUM_CALCIUM_MAGNESIUM). Where the region accepts more
            than one method, the server asks which one after the report and the layer. The answer goes straight to the
            user: do not rewrite it.
            """ + CHOICE_PHASES, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String calculateLiming(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 2'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(required = false, description = "The liming method the person asked for or chose from the buttons (its text, or the number the person typed), or BASE_SATURATION, SMP or ALUMINUM_CALCIUM_MAGNESIUM. Omit otherwise.") String method,
            @ToolParam(required = false, description = "The soil report the person chose from the buttons: its number or its text, as said or clicked. Omit until the person chooses.") String report,
            @ToolParam(required = false, description = "The layer or sample the person chose from the buttons: its number or its text. Omit until the person chooses.") String layer,
            ToolContext toolContext) {
        // O número digitado ("2") é a posição do botão: só o servidor sabe a ordem dos métodos da região.
        boolean typedNumber = SoilChoiceToken.parseNumber(method).isPresent();
        Optional<AgronomicMethod> parsed = typedNumber ? Optional.empty() : LimingMethodLabel.parse(method);
        AgronomicMethod named = parsed.orElse(null);
        if (method != null && !method.isBlank() && parsed.isEmpty() && !typedNumber) {
            return "Não conheço esse método de calagem. Posso calcular por saturação por bases, pelo índice SMP "
                    + "ou pela neutralização do alumínio com Ca e Mg; sem escolher, uso o da região da fazenda.";
        }
        SoilSelection selection = new SoilSelection(report, layer, typedNumber ? method.strip() : null);
        return run(AssistantTool.CALCULATE_LIMING, "Erro ao calcular a calagem", fieldName, toolContext,
                new Request("Calcular a calagem", selection, method),
                (field, userId, chosen) -> formatter.liming(field.getIdentification(),
                        calculations.calculateLiming(field.getId(), named, chosen, userId)));
    }

    @Tool(description = """
            Calculates the gypsum requirement (gessagem, kg/ha and total) of a field (talhão) from the subsurface
            layer (20 to 40 cm) of the chosen soil analysis report, by the method calibrated for the farm's
            region, saying whether it is recommended. Already calculated by the server: never calculate doses
            yourself. Use when the user asks about gypsum: "preciso de gesso no talhão 2?", "quanto de gesso".
            Pass the field name. The answer goes straight to the user: do not rewrite it.
            """ + CHOICE_PHASES, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String calculateGypsum(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 2'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(required = false, description = "The soil report the person chose from the buttons: its number or its text, as said or clicked. Omit until the person chooses.") String report,
            @ToolParam(required = false, description = "The layer or sample the person chose from the buttons: its number or its text. Omit until the person chooses.") String layer,
            ToolContext toolContext) {
        SoilSelection selection = new SoilSelection(report, layer);
        return run(AssistantTool.CALCULATE_GYPSUM, "Erro ao calcular a gessagem", fieldName, toolContext,
                new Request("Calcular a gessagem", selection),
                (field, userId, chosen) -> formatter.gypsum(field.getIdentification(),
                        calculations.calculateGypsum(field.getId(), chosen, userId)));
    }

    @Tool(description = """
            Checks a planting date of a field (talhão) against the ZARC (zoneamento agrícola de risco climático) of its
            municipality, soil and the cultivar group planned for the season in progress: inside or outside the window
            and the risk. Already calculated by the server.
            Use when the user asks whether a date is good to plant: "posso plantar dia 15/10 no talhão 1?".
            Pass the field name and the date in the format yyyy-MM-dd (convert what the user said; if the year is
            missing, ask). The answer goes straight to the user: do not rewrite it.
            """, returnDirect = true, resultConverter = SoilAnalysisTools.PlainTextResultConverter.class)
    public String evaluatePlantingDate(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão 1'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(description = "The planting date, format yyyy-MM-dd.") String date,
            ToolContext toolContext) {
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(date == null ? "" : date.strip());
        } catch (DateTimeParseException e) {
            return "Não entendi a data. Diga o dia, o mês e o ano, por exemplo 15/10/2026.";
        }
        return run(AssistantTool.EVALUATE_PLANTING_DATE, "Erro ao avaliar a data de plantio", fieldName, toolContext,
                new Request("Avaliar a data de plantio de " + parsed.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), SoilSelection.NONE),
                (field, userId, chosen) -> formatter.planting(field.getIdentification(),
                        plantingEvaluator.evaluate(field.getId(), userId, parsed),
                        "/talhoes/" + field.getId() + "?aba=safras"));
    }

    /** Resolve o talhão do dono e roda o cálculo; toda falha vira uma frase segura, porque a resposta vai direto ao chat. */
    private String run(AssistantTool tool, String errorPrefix, String fieldName, ToolContext toolContext,
            Request request, Calculation calculation) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        try {
            return ToolCalls.track(toolCallEventBus, requestId, tool, call -> {
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
                if (!resolution.found()) {
                    Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                            resolution.message(), request::forField);
                    // O nome digitado vem do modelo: entra como texto puro, nunca como Markdown.
                    return resolution.candidates().isEmpty() ? SeasonResultFormatter.plain(resolution.message())
                            : "Qual talhão você quer? Escolha uma das opções.";
                }
                // Laudo, camada e método copiados de uma conta anterior da conversa não valem: a pessoa escolhe de novo.
                Field found = resolution.field();
                SoilSelection chosen = choiceGuard.admit(userId, found.getId(), ExtractUtils.userMessage(toolContext),
                        request.selection());
                Request current = request.choosing(chosen);
                try {
                    String answer = calculation.apply(found, userId, chosen);
                    choiceGuard.finish(userId);
                    return answer;
                } catch (SoilChoiceRequiredException choice) {
                    choiceGuard.waitForNextChoice(userId, found.getId(), chosen);
                    // A próxima fase da calculadora: a pergunta vai no texto e as opções em botões, sem conta.
                    // O chat desenha o número, o título e o detalhe; o texto não repete a lista.
                    // O rótulo único do talhão: com dois "Talhão 1", o clique não pode voltar à escolha do talhão.
                    String field = fieldNameResolver.labelOf(userId, found);
                    List<SoilChoiceOption> options = choice.options();
                    toolCallEventBus.emitChoices(requestId, IntStream.range(0, options.size())
                            .mapToObj(i -> new Choice(options.get(i).title(),
                                    Choices.normalized(current.withChoice(field, choice.phase(),
                                            SoilChoiceToken.of(options, i))),
                                    options.get(i).detail()))
                            .toList());
                    return formatter.choice(choice.question());
                } catch (RuntimeException failed) {
                    choiceGuard.finish(userId);
                    throw failed;
                }
            });
        } catch (Exception e) {
            // A mensagem da exceção pode citar nome vindo do banco: entra como texto puro no Markdown.
            return SeasonResultFormatter.plain(UserFacingError.of(errorPrefix, e));
        }
    }

    /**
     * O pedido que estava sendo feito e o que já se escolheu. O botão de cada opção manda o pedido inteiro, com a
     * escolha, e não só o rótulo: a mensagem se explica sozinha para o roteador e para o especialista.
     */
    private record Request(String action, SoilSelection selection, String method) {

        Request(String action, SoilSelection selection) {
            this(action, selection, null);
        }

        /**
         * O mesmo pedido, só com o que a pessoa escolheu para esta conta. O método digitado como número é escolha
         * como o laudo: se a trava o descartou, ele não volta escrito no botão.
         */
        Request choosing(SoilSelection chosen) {
            boolean typedNumber = SoilChoiceToken.parseNumber(method).isPresent();
            return new Request(action, chosen, typedNumber ? chosen.method() : method);
        }

        /** O pedido sem escolha nenhuma ainda: a ação, o talhão e o método, se a pessoa já deu. */
        String forField(String field) {
            return prefix(field, method).toString();
        }

        String withChoice(String field, SoilChoicePhase phase, String option) {
            StringBuilder message = prefix(field, phase == SoilChoicePhase.METHOD ? option : method);
            String report = phase == SoilChoicePhase.REPORT ? option : selection.report();
            message.append(" com o laudo ").append(Choices.quote(report));
            String layer = phase == SoilChoicePhase.LAYER ? option : selection.layer();
            if (!NameRefs.isMissing(layer)) {
                message.append(" e a camada ").append(Choices.quote(layer));
            }
            return message.toString();
        }

        private StringBuilder prefix(String field, String chosenMethod) {
            StringBuilder message = new StringBuilder(action).append(' ').append(Choices.ref("do talhão", field));
            if (!NameRefs.isMissing(chosenMethod)) {
                message.append(" pelo método ").append(Choices.quote(chosenMethod));
            }
            return message;
        }
    }

    /** A unidade da produtividade que a pessoa falou; a conversão entre elas é do servidor. */
    private enum YieldUnit {
        BAGS_PER_HECTARE, TONS_PER_HECTARE;

        /** Sem unidade, sacas por hectare; unidade desconhecida devolve {@code null}. */
        static YieldUnit of(String unit) {
            if (unit == null || unit.isBlank()) {
                return BAGS_PER_HECTARE;
            }
            return switch (unit.strip().toLowerCase(Locale.ROOT).replace(" ", "")) {
                case "sc/ha" -> BAGS_PER_HECTARE;
                case "t/ha" -> TONS_PER_HECTARE;
                default -> null;
            };
        }
    }

    @FunctionalInterface
    private interface Calculation {
        String apply(Field field, String userId, SoilSelection chosen);
    }
}
