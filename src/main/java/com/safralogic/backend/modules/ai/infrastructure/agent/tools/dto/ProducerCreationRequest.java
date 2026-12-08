package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/**
 * Cadastro de produtor pelo chat. Sem CPF/CNPJ (LGPD): a pessoa digita o documento no campo do cartão de Confirmar, e
 * o número vai direto ao servidor, sem passar pelo modelo.
 */
public record ProducerCreationRequest(
                @ToolParam(description = "The full name of the agricultural producer.") String name,

                @ToolParam(description = "The email address for contact.") String email,

                @ToolParam(description = "The WhatsApp phone number for contact.") String whatsapp) {

}
