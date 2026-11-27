package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.farm.application.facade.FarmDetailsLister;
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
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.FarmUpdateRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.farm.application.facade.FarmModuleFacade;
import com.safralogic.backend.modules.farm.domain.dto.request.CreateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.request.UpdateFarmDomainRequest;
import com.safralogic.backend.modules.farm.domain.dto.response.FarmResponseDetails;
import com.safralogic.backend.modules.farm.domain.entity.Farm;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FarmTools {

    private final FarmModuleFacade farmFacade;
    private final FarmDetailsLister farmDetailsLister;
    private final ProducerNameResolver producerNameResolver;
    private final FarmNameResolver farmNameResolver;
    private final ToolCallEventBus toolCallEventBus;
    private final FlowCloser flowStateService;
    private final ActionProposer pendingActionService;

    // Ferramenta para meu agente PROPOR o cadastro de uma fazenda (grava só no Confirmar).
    @Tool(description = "Proposes the registration of a new farm (fazenda) for a specific producer. Nothing is saved: the user must click Confirmar on the card shown in the chat. It requires the farm name, city, state and producer name. The producer is looked up by name; if the name matches none or several, the options are shown to the user as buttons.")
    public String createFarm(FarmCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.CREATE_FARM, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            ProducerNameResolver.Resolution resolution = producerNameResolver.resolve(userId,
                    request.producerName());
            if (!resolution.found()) {
                return Choices.offerLabels(toolCallEventBus, requestId, call, "produtor", request.producerName(),
                        resolution.candidates(), resolution.message(), label -> createFarmRequest(request, label));
            }

            Producer producer = resolution.producer();
            Long producerId = producer.getId();
            // O produtor do resumo é o achado no sistema, não o texto que o modelo repassou.
            List<String> summary = List.of("Fazenda: " + request.farmName(), "Cidade: " + request.city(),
                    "Estado: " + request.state(), "Produtor: " + producer.getName());

            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.CREATE, summary, null, () -> {
                Farm created = farmFacade.createFarm(new CreateFarmDomainRequest(request.farmName(), request.city(),
                        request.state(), producerId, userId));
                return ActionResult.saved("Fazenda " + request.farmName() + " cadastrada para " + producer.getName()
                        + ".", "/fazendas/" + created.getId());
            }));
            if (refused != null) {
                return refused;
            }
            // A conversa do cadastro acaba aqui: o que falta é o clique, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            return ToolReplies.awaitingConfirmation("cadastro da fazenda " + request.farmName());
        });
    }

    // Ferramenta para meu agente PROPOR a edição de uma fazenda.
    @Tool(description = "Proposes changes to an existing farm (fazenda): name, city or state. The farm is found by its current name. Nothing is saved: the user must click Confirmar on the card shown in the chat. Send only the fields that change.")
    public String updateFarm(FarmUpdateRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.UPDATE_FARM, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            FarmNameResolver.Resolution resolution = farmNameResolver.resolve(userId, request.farmName());
            if (!resolution.found()) {
                return Choices.offerLabels(toolCallEventBus, requestId, call, "fazenda", request.farmName(),
                        resolution.candidates(), resolution.message(), label -> updateFarmRequest(request, label));
            }
            // Relê pela fachada: confere o dono e traz os dados atuais para o antes e depois.
            Farm current = farmFacade.findFarmById(resolution.farm().getId(), userId);

            List<Edits.Field<Farm>> fields = List.of(
                    Edits.text("name", "Nome", Farm::getName, request.newName()),
                    Edits.text("city", "Cidade", Farm::getCity, request.city()),
                    Edits.text("state", "Estado", Farm::getState, request.state()));
            List<String> changes = Edits.lines(current, fields);
            if (changes.isEmpty()) {
                return call.fail("Nada para alterar: os dados informados são iguais aos atuais ou não foram informados.");
            }
            List<String> summary = new ArrayList<>();
            summary.add("Fazenda: " + current.getName());
            summary.addAll(changes);

            Long id = current.getId();
            String link = "/fazendas/" + id;
            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link,
                    ReversibleEdit.<Farm>of(
                            () -> farmFacade.findFarmById(id, userId), current, fields,
                            (base, values) -> farmFacade.updateFarm(new UpdateFarmDomainRequest(id,
                                    values.of("name", base.getName()), values.of("city", base.getCity()),
                                    values.of("state", base.getState()), userId)),
                            "Fazenda " + (request.newName() == null || request.newName().isBlank()
                                    ? current.getName() : request.newName().strip()) + " atualizada.",
                            "Voltar a fazenda " + current.getName() + " aos dados anteriores",
                            "Fazenda " + current.getName() + " voltou aos dados anteriores.", link)));
            if (refused != null) {
                return refused;
            }
            return ToolReplies.awaitingConfirmation("edição da fazenda " + current.getName());
        });
    }

    // Ferramenta para listar fazendas do usuário
    @Tool(description = "Lists all active farms (fazendas) associated with the authenticated user. This is helpful when you need to know which farms are available for the current user to perform other actions like creating fields or operations. Returns a list with farm details including name, location, and field count.")
    public List<FarmResponseDetails> getFarms(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.GET_FARMS,
                () -> farmDetailsLister.listFarmDetails(userId));
    }

    /** O pedido inteiro que o botão do produtor envia: leva os dados que a pessoa já deu; campo ausente não entra. */
    private static String createFarmRequest(FarmCreationRequest request, String producerLabel) {
        StringBuilder message = new StringBuilder("Criar a fazenda");
        if (!NameRefs.isMissing(request.farmName())) {
            message.append(' ').append(request.farmName().strip());
        }
        boolean hasCity = !NameRefs.isMissing(request.city());
        boolean hasState = !NameRefs.isMissing(request.state());
        if (hasCity) {
            message.append(" em ").append(request.city().strip());
            if (hasState) {
                message.append(" (").append(request.state().strip()).append(')');
            }
        } else if (hasState) {
            message.append(" em ").append(request.state().strip());
        }
        return message.append(' ').append(Choices.ref("para o produtor", producerLabel)).toString();
    }

    /** O pedido inteiro que o botão da fazenda envia na edição: só o que mudou entra. */
    private static String updateFarmRequest(FarmUpdateRequest request, String farmLabel) {
        List<String> given = new ArrayList<>();
        Choices.addGiven(given, "nome novo ", request.newName());
        Choices.addGiven(given, "cidade ", request.city());
        Choices.addGiven(given, "estado ", request.state());
        return Choices.editRequest("a fazenda", farmLabel, given);
    }
}
