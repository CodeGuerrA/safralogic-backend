package com.safralogic.backend.modules.ai.infrastructure.tools.registration;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.application.service.FlowStateService;
import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.ProducerCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.application.service.FindAllProducerDetailsService;
import com.safralogic.backend.modules.producer.domain.dto.request.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProducerTools {

    private final CreateProducerService createProducerService;
    private final FindAllProducerDetailsService findAllProducerDetailsService;
    private final ToolCallEventBus toolCallEventBus;
    private final FlowStateService flowStateService;

    // Ferramenta para meu agente listar os produtores.
    @Tool(description = "Lists all active producers (produtores) associated with the authenticated user. This should be the first step when the user wants to manage, update, or associate farms with a producer. It returns detailed information about each producer, including name, contact info, and documents.")
    public List<ProducerResponseDetails> listProducers(ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listProducers\"}");

        try {
            List<ProducerResponseDetails> producers = findAllProducerDetailsService.execute(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listProducers\"}");
            return producers;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listProducers\"}");
            throw e;
        }
    }

    // Ferramenta para meu agente fazer o cadastro de um produtor.
    @Tool(description = "Useful for registering a new agricultural producer (produtor) in the system. It requires the producer's name, email, WhatsApp, document number, document type (must be either 'CPF' for individuals or 'CNPJ' for companies). This is a foundational step before adding farms or fields.")
    public void createProducer(ProducerCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        String userId = ExtractUtils.requireUserId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createProducer\"}");

        try {
            createProducerService
                    .execute(new CreateProducerDomainRequest(request.name(), request.email(), request.whatsapp(),
                            request.document(), request.documentType(), userId));
            // O cadastro terminou de verdade: o fluxo de conversa acaba aqui, sem depender do texto do modelo.
            flowStateService.clearFlow(userId);
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createProducer\"}");
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createProducer\"}");
            throw e;
        }
    }

}
