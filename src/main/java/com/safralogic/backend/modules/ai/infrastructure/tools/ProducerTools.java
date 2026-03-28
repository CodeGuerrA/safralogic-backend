package com.safralogic.backend.modules.ai.infrastructure.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.ai.infrastructure.event.ToolCallEventBus;
import com.safralogic.backend.modules.producer.application.service.CreateProducerService;
import com.safralogic.backend.modules.producer.domain.dto.CreateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ProducerTools {

    private final CreateProducerService createProducerService;
    private final ToolCallEventBus toolCallEventBus;

    @Tool(description = "Create a new producer in the system. documentType must be CPF or CNPJ.")
    public String createProducer(String name, String email, String whatsapp, String document, String documentType,
            String userId, ToolContext toolContext) {
        String requestId = extractRequestId(toolContext);
        toolCallEventBus.emit(requestId, "{\"event\":\"tool_start\",\"tool\":\"createProducer\"}");

        try {
            DocumentType type = DocumentType.valueOf(documentType.toUpperCase());
            createProducerService.execute(new CreateProducerDomainRequest(name, email, whatsapp, document, type, userId));
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_done\",\"tool\":\"createProducer\"}");
            return "Produtor criado com sucesso.";
        } catch (Exception e) {
            toolCallEventBus.emit(requestId, "{\"event\":\"tool_error\",\"tool\":\"createProducer\"}");
            throw e;
        }
    }

    private String extractRequestId(ToolContext toolContext) {
        if (toolContext == null) return null;
        Object id = toolContext.getContext().get("requestId");
        return id instanceof String s ? s : null;
    }
}
