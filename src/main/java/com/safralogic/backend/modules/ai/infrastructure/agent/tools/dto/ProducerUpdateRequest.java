package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/** Edição de produtor pelo chat. O documento (CPF/CNPJ) não se altera por aqui. */
public record ProducerUpdateRequest(
                @ToolParam(required = false, description = "The CURRENT name of the producer to edit (used only to find the record). If the person did not say, call without it: the tool shows the person's producers as buttons.") String producerName,

                @ToolParam(required = false, description = "The new full name. Omit when the name does not change.") String newName,

                @ToolParam(required = false, description = "The new e-mail. Omit when it does not change.") String email,

                @ToolParam(required = false, description = "The new WhatsApp number, digits only. Omit when it does not change.") String whatsapp) {
}
