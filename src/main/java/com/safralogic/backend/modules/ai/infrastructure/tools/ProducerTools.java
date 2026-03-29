package com.safralogic.backend.modules.ai.infrastructure.tools;

import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.ProducerCreationRequest;
import com.safralogic.backend.modules.ai.infrastructure.tools.dto.ProducerSummary;
import com.safralogic.backend.modules.ai.infrastructure.utils.ExtractUtils;
import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.application.service.FindProducerService;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProducerTools {

    private final CreateProducerService createProducerService;
    private final FindProducerService findProducerService;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "List all registered producers for the authenticated user.")
    public List<ProducerSummary> listProducers(String userId, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"listProducers\"}");

        try {
            List<ProducerSummary> producers = findProducerService.executeAll(userId)
                    .stream()
                    .map(ProducerSummary::from)
                    .toList();
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"listProducers\"}");
            return producers;
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"listProducers\"}");
            throw e;
        }
    }

    @Tool(description = "Create a new producer in the system. documentType must be CPF or CNPJ.")
    public void createProducer(ProducerCreationRequest request, ToolContext toolContext) {
        String requestId = ExtractUtils.extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createProducer\"}");

        try {
            createProducerService
                    .execute(new CreateProducerDomainRequest(request.name(), request.email(), request.whatsapp(),
                            request.document(), request.documentType(), request.userId()));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createProducer\"}");
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createProducer\"}");
            throw e;
        }
    }

}
