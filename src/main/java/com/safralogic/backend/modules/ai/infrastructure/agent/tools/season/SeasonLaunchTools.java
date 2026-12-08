package com.safralogic.backend.modules.ai.infrastructure.agent.tools.season;

import static com.safralogic.backend.shared.util.BrazilDateTime.nowDate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.exception.UserFacingError;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.cycle.application.facade.SeasonReader;
import com.safralogic.backend.modules.cycle.application.facade.SeasonWriter;
import com.safralogic.backend.modules.cycle.domain.dto.SeasonView;
import com.safralogic.backend.modules.cycle.domain.entity.Cycle;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

/**
 * Iniciar a safra e lançar a colheita pelo chat. Só PROPÕE; grava no Confirmar, com o dono do contexto do servidor.
 * A colheita tem Desfazer (devolve exatamente o que estava, se ninguém mexeu); iniciar a safra não tem, porque o
 * assistente nunca apaga e a safra só se encerra pela ficha do talhão.
 */
@Component
@RequiredArgsConstructor
public class SeasonLaunchTools {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ToolCallEventBus toolCallEventBus;
    private final FieldNameResolver fieldNameResolver;
    private final SeasonReader seasons;
    private final SeasonWriter writer;
    private final ActionProposer pendingActionService;

    @Tool(description = """
            Proposes starting a new crop season (safra) of a field (talhão), with the crop the field already has.
            Nothing is saved: the user must click Confirmar on the card shown in the chat. There is no undo for it.
            Use when the user says: "inicie a safra do Talhão Norte", "comece a safra de soja no talhão 2".
            Pass the field name (omit it when the person did not say; the tool shows their fields as buttons).
            Pass startedOn (yyyy-MM-dd) only when the user gave the day the season began; otherwise omit it (today).
            A field with a season in progress cannot start another.
            """)
    public String startSeason(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão Norte'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(required = false, description = "The day the season began, format yyyy-MM-dd. Omit for today.") String startedOn,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.START_SEASON, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                LocalDate day = null;
                if (!NameRefs.isMissing(startedOn)) {
                    try {
                        day = LocalDate.parse(startedOn.strip());
                    } catch (DateTimeParseException e) {
                        return call.fail("Não entendi a data de início. Diga o dia, o mês e o ano, por exemplo 20/09/2026.");
                    }
                }
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
                if (!resolution.found()) {
                    return Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                            resolution.message(), label -> "Iniciar a safra " + Choices.ref("do talhão", label));
                }
                Field field = resolution.field();
                // A fachada confere o dono do talhão (404 para o de outra conta).
                Optional<SeasonView> active = seasons.findActiveSeason(field.getId(), userId);
                if (active.isPresent()) {
                    return call.fail(NameRefs.named("O talhão", field.getIdentification())
                            + " já tem a safra " + active.get().name()
                            + " em andamento. Nada para propor.");
                }
                if (NameRefs.isMissing(field.getCurrentCrop())) {
                    return call.fail(NameRefs.named("O talhão", field.getIdentification())
                            + " não tem cultura definida: a pessoa preenche na ficha do talhão antes de iniciar a safra.");
                }

                Long fieldId = field.getId();
                LocalDate startedDay = day;
                String link = seasonsLink(fieldId);
                List<String> summary = List.of("Talhão: " + field.getIdentification(),
                        "Cultura: " + field.getCurrentCrop().strip(),
                        "Início: " + (day == null ? nowDate() : day).format(DATE),
                        "Sem Desfazer: depois de iniciada, a safra só se encerra pela ficha do talhão.");

                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.CREATE, summary, link, () -> {
                                    SeasonView started = writer.startSeason(fieldId, userId, startedDay);
                                    return ActionResult.saved("Safra iniciada: " + started.name() + ".", link);
                                }));
                if (refused != null) {
                    return refused;
                }
                return ToolReplies.awaitingConfirmation("início da safra "
                        + NameRefs.named("do talhão", field.getIdentification()));
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao iniciar a safra", e);
        }
    }

    @Tool(description = """
            Proposes recording (or correcting) the harvest of the season in progress of a field (talhão): bags of 60 kg
            from the weighing ticket (romaneio), harvested area and price per bag. Nothing is saved: the user must click
            Confirmar on the card shown in the chat, and can undo afterwards.
            Use when the user says: "colhi 7200 sacas no Talhão Norte", "lance a colheita: 3.500 sacas a R$ 118,50".
            The figures come from the user exactly as said: never estimate or compute them. harvestedBags is mandatory;
            ask for it if missing. Omit harvestedAreaHectares when the whole field was harvested; omit salePricePerBag
            when the user gave no price.
            """)
    public String recordHarvest(
            @ToolParam(required = false, description = "The name (identification) of the field, e.g. 'Talhão Norte'. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
            @ToolParam(description = "Bags of 60 kg from the weighing ticket, 0 or more, up to 2 decimal places.") BigDecimal harvestedBags,
            @ToolParam(required = false, description = "Harvested area in hectares, greater than zero. Omit when the whole field was harvested.") BigDecimal harvestedAreaHectares,
            @ToolParam(required = false, description = "Price of one bag in reais, greater than zero, up to 2 decimal places. Omit when not given.") BigDecimal salePricePerBag,
            ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        try {
            return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.RECORD_HARVEST, call -> {
                String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
                if (busy != null) {
                    return busy;
                }
                if (!Cycle.isValidHarvest(harvestedBags, harvestedAreaHectares, salePricePerBag)) {
                    return call.fail("Informe as sacas colhidas (0 ou mais, até 2 casas decimais); a área colhida e o "
                            + "preço da saca, quando informados, devem ser maiores que zero.");
                }
                FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, fieldName);
                if (!resolution.found()) {
                    return Choices.offerFields(toolCallEventBus, requestId, call, fieldName, resolution.candidates(),
                            resolution.message(), label -> "Lançar a colheita de " + Edits.decimal(harvestedBags)
                                    + " sacas " + Choices.ref("do talhão", label));
                }
                Field field = resolution.field();
                // A fachada confere o dono do talhão (404 para o de outra conta).
                Optional<SeasonView> active = seasons.findActiveSeason(field.getId(), userId);
                if (active.isEmpty()) {
                    return call.fail(NameRefs.named("O talhão", field.getIdentification())
                            + " não tem safra em andamento: inicie a safra antes de lançar a colheita.");
                }
                SeasonView current = active.get();
                // Sem área, a colheita vale o talhão todo: o cartão mostra o número que será gravado.
                BigDecimal area = harvestedAreaHectares != null ? harvestedAreaHectares
                        : current.harvestedAreaHectares() == null ? field.getArea() : null;
                List<Edits.Field<SeasonView>> fields = List.of(
                        Edits.number("bags", "Sacas colhidas (60 kg)", SeasonView::harvestedBags, harvestedBags),
                        Edits.number("area", "Área colhida (ha)", SeasonView::harvestedAreaHectares, area),
                        Edits.number("price", "Preço da saca (R$)", SeasonView::salePricePerBag, salePricePerBag));
                if (Edits.changed(current, fields).isEmpty()) {
                    return call.fail("Nada para alterar: a colheita já está com esses valores.");
                }

                Long cycleId = current.cycleId();
                String link = seasonsLink(field.getId());
                String what = "a safra " + current.name() + " " + NameRefs.named("do talhão", field.getIdentification());
                List<String> summary = new ArrayList<>();
                summary.add("Safra: " + current.name() + " " + NameRefs.named("no talhão", field.getIdentification()));
                summary.addAll(Edits.lines(current, fields));

                String refused = Proposals.submit(toolCallEventBus, requestId, call,
                        () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link,
                                ReversibleEdit.<SeasonView>of(
                                        () -> seasons.findSeason(cycleId, userId), current, fields,
                                        (base, values) -> writer.recordHarvest(cycleId,
                                                values.of("bags", base.harvestedBags()),
                                                values.of("area", base.harvestedAreaHectares()),
                                                values.of("price", base.salePricePerBag()), userId),
                                        (base, values) -> writer.restoreHarvest(cycleId,
                                                values.of("bags", base.harvestedBags()),
                                                values.of("area", base.harvestedAreaHectares()),
                                                values.of("price", base.salePricePerBag()), userId),
                                        "Colheita lançada: " + Edits.decimal(harvestedBags) + " sacas em "
                                                + field.getIdentification() + ".",
                                        "Voltar a colheita ao que estava antes",
                                        "A colheita de " + field.getIdentification() + " voltou ao que estava antes.",
                                        link)));
                if (refused != null) {
                    return refused;
                }
                return ToolReplies.awaitingConfirmation("colheita de " + what);
            });
        } catch (Exception e) {
            return UserFacingError.of("Erro ao lançar a colheita", e);
        }
    }

    private static String seasonsLink(Long fieldId) {
        return "/talhoes/" + fieldId + "?aba=safras";
    }
}
