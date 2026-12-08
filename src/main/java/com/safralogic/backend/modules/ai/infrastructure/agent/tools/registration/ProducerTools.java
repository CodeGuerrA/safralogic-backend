package com.safralogic.backend.modules.ai.infrastructure.agent.tools.registration;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.producer.application.facade.DocumentNumberCheck;
import com.safralogic.backend.modules.producer.application.facade.ProducerDetailsLister;
import com.safralogic.backend.modules.ai.application.port.FlowCloser;
import com.safralogic.backend.modules.ai.application.port.ActionProposer;
import com.safralogic.backend.modules.ai.domain.enums.ActionType;
import com.safralogic.backend.modules.ai.domain.model.ActionResult;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.AssistantTool;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.ToolCalls;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Choices;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.DocumentInputCommand;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.Edits;
import com.safralogic.backend.modules.ai.infrastructure.agent.event.Proposals;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ReversibleEdit;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.ToolReplies;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.ProducerCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto.ProducerUpdateRequest;
import com.safralogic.backend.modules.ai.infrastructure.agent.support.ExtractUtils;
import com.safralogic.backend.modules.producer.application.facade.ProducerModuleFacade;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.request.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.entity.Producer;

import lombok.RequiredArgsConstructor;

/**
 * As ferramentas que gravam só PROPÕEM: guardam o comando em {@link ActionProposer} e mostram o cartão
 * de Confirmar. Quem grava é o clique da pessoa, pelo endpoint de ações.
 */
@Component
@RequiredArgsConstructor
public class ProducerTools {

    private final ProducerModuleFacade producerFacade;
    private final ProducerDetailsLister producerDetailsLister;
    private final ProducerNameResolver producerNameResolver;
    private final ToolCallEventBus toolCallEventBus;
    private final FlowCloser flowStateService;
    private final ActionProposer pendingActionService;
    private final DocumentNumberCheck documentCheck;

    // Ferramenta para meu agente listar os produtores.
    @Tool(description = "Lists all active producers (produtores) associated with the authenticated user. This should be the first step when the user wants to manage, update, or associate farms with a producer. It returns detailed information about each producer, including name, contact info and the document type; the CPF/CNPJ number is never returned (the document field is always a mask).")
    public List<ProducerResponseDetails> listProducers(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.LIST_PRODUCERS,
                () -> producerDetailsLister.listProducerDetails(userId));
    }

    // Ferramenta para meu agente PROPOR o cadastro de um produtor (grava só no Confirmar).
    @Tool(description = "Proposes the registration of a new agricultural producer (produtor). Nothing is saved: the user must click Confirmar on the card shown in the chat. It requires the producer's name, email and WhatsApp. The CPF/CNPJ is NOT a parameter: the user types it in the field of the confirmation card, and it never goes through the chat. This is a foundational step before adding farms or fields.")
    public String createProducer(ProducerCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.CREATE_PRODUCER, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            // O CPF/CNPJ não passa pelo modelo (LGPD): a pessoa digita no campo do cartão e ele chega no confirmar.
            List<String> summary = List.of(String.format("Produtor: %s", request.name()),
                    String.format("E-mail: %s", request.email()), String.format("WhatsApp: %s", request.whatsapp()));

            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.proposeWithInput(userId,
                            ExtractUtils.conversationId(toolContext, userId), ActionType.CREATE, summary, null,
                            DocumentInputCommand.of(documentCheck, document -> {
                                Producer created = producerFacade.createProducer(new CreateProducerDomainRequest(
                                        request.name(), request.email(), request.whatsapp(), document.digits(),
                                        document.type(), userId));
                                return ActionResult.saved("Produtor " + created.getName() + " cadastrado.",
                                        "/produtores/" + created.getId());
                            })));
            if (refused != null) {
                return refused;
            }
            // A conversa do cadastro acaba aqui: o que falta é o clique, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            return ToolReplies.awaitingConfirmation("cadastro do produtor " + request.name())
                    + " Diga também que o CPF ou CNPJ se digita no campo do cartão, sem escrever no chat.";
        });
    }

    // Ferramenta para meu agente PROPOR a edição dos dados de um produtor.
    @Tool(description = "Proposes changes to the contact data of an existing producer (name, email, WhatsApp). The producer is found by its current name. Nothing is saved: the user must click Confirmar on the card shown in the chat. Send only the fields that change. The document (CPF/CNPJ) cannot be changed here.")
    public String updateProducer(ProducerUpdateRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);

        return ToolCalls.track(toolCallEventBus, requestId, AssistantTool.UPDATE_PRODUCER, call -> {
            String busy = Proposals.refuseSecond(toolCallEventBus, requestId, call);
            if (busy != null) {
                return busy;
            }
            ProducerNameResolver.Resolution resolution = producerNameResolver.resolve(userId, request.producerName());
            if (!resolution.found()) {
                return Choices.offerLabels(toolCallEventBus, requestId, call, "produtor", request.producerName(),
                        resolution.candidates(), resolution.message(), label -> updateProducerRequest(request, label));
            }
            // Relê pela fachada: confere o dono e traz os dados atuais para o antes e depois.
            Producer current = producerFacade.findProducerById(resolution.producer().getId(), userId);

            List<Edits.Field<Producer>> fields = List.of(
                    Edits.text("name", "Nome", Producer::getName, request.newName()),
                    Edits.email("email", "E-mail", Producer::getEmail, request.email()),
                    Edits.text("whatsapp", "WhatsApp", Producer::getWhatsapp, request.whatsapp()));
            List<String> changes = Edits.lines(current, fields);
            if (changes.isEmpty()) {
                return call.fail("Nada para alterar: os dados informados são iguais aos atuais ou não foram informados.");
            }
            List<String> summary = new ArrayList<>();
            summary.add("Produtor: " + current.getName());
            summary.addAll(changes);

            Long id = current.getId();
            String link = "/produtores/" + id;
            String refused = Proposals.submit(toolCallEventBus, requestId, call,
                    () -> pendingActionService.propose(userId, ExtractUtils.conversationId(toolContext, userId),
                                ActionType.UPDATE, summary, link,
                    ReversibleEdit.<Producer>of(
                            () -> producerFacade.findProducerById(id, userId), current, fields,
                            // Documento nulo = não mexer nele.
                            (base, values) -> producerFacade.updateProducer(new UpdateProducerDomainRequest(id,
                                    values.of("name", base.getName()), values.of("email", base.getEmail()),
                                    values.of("whatsapp", base.getWhatsapp()), null, null, userId)),
                            "Produtor " + (request.newName() == null || request.newName().isBlank()
                                    ? current.getName() : request.newName().strip()) + " atualizado.",
                            "Voltar o produtor " + current.getName() + " aos dados anteriores",
                            "Produtor " + current.getName() + " voltou aos dados anteriores.", link)));
            if (refused != null) {
                return refused;
            }
            return ToolReplies.awaitingConfirmation("edição do produtor " + current.getName());
        });
    }

    /** O pedido inteiro que o botão do produtor envia na edição: só o que mudou entra. */
    private static String updateProducerRequest(ProducerUpdateRequest request, String producerLabel) {
        List<String> given = new ArrayList<>();
        Choices.addGiven(given, "nome novo ", request.newName());
        Choices.addGiven(given, "e-mail ", request.email());
        Choices.addGiven(given, "WhatsApp ", request.whatsapp());
        return Choices.editRequest("o produtor", producerLabel, given);
    }
}
