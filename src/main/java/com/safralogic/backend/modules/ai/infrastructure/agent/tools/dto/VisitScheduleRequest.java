package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import org.springframework.ai.tool.annotation.ToolParam;

/** Agendamento de visita técnica pelo chat: a visita nasce aberta, na data pedida, e grava só no Confirmar. */
public record VisitScheduleRequest(
                @ToolParam(required = false, description = "The name (identification) of the field (talhão) as the user wrote it. If the person did not say, call without it: the tool shows the person's fields as buttons.") String fieldName,
                @ToolParam(description = "Short title saying what the visit is for, in pt-BR, as the user put it (e.g. \"Conferir a emergência da soja\").") String title,
                @ToolParam(description = "The visit date, format YYYY-MM-DD.") String date) {
}
