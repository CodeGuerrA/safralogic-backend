package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.field.application.facade.FieldDetailsLister;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.NameRefs;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FieldCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FieldUpdateRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.operation.FieldNameResolver;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.field.application.facade.FieldRegistrar;
import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.response.FieldResponseDetails;
import com.safralogic.backend.modules.field.domain.entity.Field;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FieldTools {

    /** A coluna da área guarda 4 casas: o cartão já mostra o valor que será gravado, e o desfazer compara igual. */
    private static final int AREA_SCALE = 4;

    private final FieldRegistrar fieldRegistrar;
    private final FieldDetailsLister fieldDetailsLister;
    private final ToolCallEventBus toolCallEventBus;
    private final FlowCloser flowStateService;
    private final FarmNameResolver farmNameResolver;
    private final FieldNameResolver fieldNameResolver;
    private final ActionProposer pendingActionService;

    // Ferramenta para meu agente PROPOR o cadastro de um talhao (grava só no Confirmar).
    @Tool(description = "Proposes the registration of a new field (talhão) within a specific farm. Nothing is saved: the user must click Confirmar on the card shown in the chat. It requires the farm name, identification (the name of the field), area (in hectares), current crop (e.g., Soy, Corn) and soil type. The farm is looked up by name; if the name matches none or several, the options are shown to the user as buttons.")
    public String createField(FieldCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.CREATE_FIELD, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            if (request.area() == null) {
                return call.fail("Informe a área do talhão em hectares.");
            }
            FarmNameResolver.Resolution resolution = farmNameResolver.resolve(userId, request.farmName());
            if (!resolution.found()) {
                return Choices.offerLabels(toolCallEventBus, requestId, call, "fazenda", request.farmName(),
                        resolution.candidates(), resolution.message(), label -> createFieldRequest(request, label));
            }

            Farm farm = resolution.farm();
            Long farmId = farm.getId();
            // A fazenda do resumo é a achada no sistema, não o texto que o modelo repassou.
            List<String> summary = new ArrayList<>();
            summary.add("Talhão: " + request.identification());
            summary.add("Fazenda: " + farm.getName());
            summary.add("Área: " + Edits.decimal(columnScale(request.area())) + " ha");
            summary.add("Cultura: " + request.currentCrop());
            summary.add("Solo: " + request.soilType());

            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.CREATE, summary, null, () -> {
                Field created = fieldRegistrar.createField(new CreateFieldDomainRequest(farmId,
                        request.identification(), columnScale(request.area()), request.currentCrop(), request.soilType(), userId));
                return ActionResult.saved("Talhão " + request.identification() + " cadastrado na fazenda "
                        + farm.getName() + ".", "/talhoes/" + created.getId());
            }));
            if (refused != null) {
                return refused;
            }
            // A conversa do cadastro acaba aqui: o que falta é o clique, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            return ToolReplies.awaitingConfirmation("cadastro do talhão " + request.identification());
        });
    }

    // Ferramenta para meu agente PROPOR a edição de um talhão.
    @Tool(description = "Proposes changes to an existing field (talhão): identification, area, current crop or soil type. The field is found by its current name. Nothing is saved: the user must click Confirmar on the card shown in the chat. Send only the fields that change.")
    public String updateField(FieldUpdateRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.UPDATE_FIELD, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            FieldNameResolver.Resolution resolution = fieldNameResolver.resolve(userId, request.fieldName());
            if (!resolution.found()) {
                return Choices.offerFields(toolCallEventBus, requestId, call, request.fieldName(),
                        resolution.candidates(), resolution.message(), label -> updateFieldRequest(request, label));
            }
            // Relê pela fachada: confere o dono e traz os dados atuais para o antes e depois.
            Field current = fieldRegistrar.findFieldById(resolution.field().getId(), userId);

            List<Edits.Field<Field>> fields = List.of(
                    Edits.text("identification", "Nome", Field::getIdentification, request.newIdentification()),
                    Edits.number("area", "Área (ha)", Field::getArea, columnScale(request.area())),
                    Edits.text("currentCrop", "Cultura", Field::getCurrentCrop, request.currentCrop()),
                    Edits.text("soilType", "Solo", Field::getSoilType, request.soilType()));
            List<String> changes = Edits.lines(current, fields);
            if (changes.isEmpty()) {
                return call.fail("Nada para alterar: os dados informados são iguais aos atuais ou não foram informados.");
            }
            List<String> summary = new ArrayList<>();
            summary.add("Talhão: " + current.getIdentification());
            summary.addAll(changes);

            Long id = current.getId();
            String link = "/talhoes/" + id;
            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link,
                    ReversibleEdit.<Field>of(
                            () -> fieldRegistrar.findFieldById(id, userId), current, fields,
                            (base, values) -> fieldRegistrar.updateField(new UpdateFieldDomainRequest(id,
                                    values.of("identification", base.getIdentification()),
                                    values.of("area", base.getArea()),
                                    values.of("currentCrop", base.getCurrentCrop()),
                                    values.of("soilType", base.getSoilType()), userId)),
                            "Talhão " + (request.newIdentification() == null || request.newIdentification().isBlank()
                                    ? current.getIdentification() : request.newIdentification().strip())
                                    + " atualizado.",
                            "Voltar o talhão " + current.getIdentification() + " aos dados anteriores",
                            "Talhão " + current.getIdentification() + " voltou aos dados anteriores.", link)));
            if (refused != null) {
                return refused;
            }
            return ToolReplies.awaitingConfirmation("edição do talhão " + current.getIdentification());
        });
    }

    // Ferramenta para meu agente listar os talhoes de uma fazenda.
    @Tool(description = "Lists all registered fields (talhões) for a specific farm of the authenticated user. This is essential for knowing which fields exist in a farm before performing operations like adding a soil analysis or recording an operation. Requires the farm name. Returns a list of field details including identification, area, and current crop.")
    public List<FieldResponseDetails> listFields(String farmName, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_FIELDS,
                () -> fieldDetailsLister.listFieldDetailsByFarmName(farmName, userId));
    }

    /** O pedido inteiro que o botão da fazenda envia: leva os dados que a pessoa já deu; campo ausente não entra. */
    private static String createFieldRequest(FieldCreationRequest request, String farmLabel) {
        StringBuilder message = new StringBuilder("Criar o talhão");
        if (!NameRefs.isMissing(request.identification())) {
            message.append(' ').append(request.identification().strip());
        }
        message.append(' ').append(Choices.ref("na fazenda", farmLabel));
        List<String> given = new ArrayList<>();
        if (request.area() != null) {
            given.add(Edits.decimal(columnScale(request.area())) + " ha");
        }
        Choices.addGiven(given, "cultura ", request.currentCrop());
        Choices.addGiven(given, "solo ", request.soilType());
        if (!given.isEmpty()) {
            message.append(", com ").append(String.join(", ", given));
        }
        return message.toString();
    }

    /** O pedido inteiro que o botão do talhão envia na edição: só o que mudou entra. */
    private static String updateFieldRequest(FieldUpdateRequest request, String fieldLabel) {
        List<String> given = new ArrayList<>();
        Choices.addGiven(given, "nome novo ", request.newIdentification());
        if (request.area() != null) {
            given.add("área " + Edits.decimal(columnScale(request.area())) + " ha");
        }
        Choices.addGiven(given, "cultura ", request.currentCrop());
        Choices.addGiven(given, "solo ", request.soilType());
        return Choices.editRequest("o talhão", fieldLabel, given);
    }

    private static BigDecimal columnScale(BigDecimal area) {
        return area == null ? null : area.setScale(AREA_SCALE, RoundingMode.HALF_UP);
    }
}
