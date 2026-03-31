package com.safralogic.backend.modules.ai.infrastructure.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

import com.safralogic.backend.modules.producer.domain.enums.DocumentType;

public record ProducerCreationRequest(
                @ToolParam(description = "The full name of the agricultural producer.") String name,

                @ToolParam(description = "The email address for contact.") String email,

                @ToolParam(description = "The WhatsApp phone number for contact.") String whatsapp,

                @ToolParam(description = "The official document number (CPF or CNPJ).") String document,

                @ToolParam(description = "The type of document provided (e.g., CPF, CNPJ).") DocumentType documentType,

                @ToolParam(description = "The unique identifier of the user creating the producer.") String userId) {

}
