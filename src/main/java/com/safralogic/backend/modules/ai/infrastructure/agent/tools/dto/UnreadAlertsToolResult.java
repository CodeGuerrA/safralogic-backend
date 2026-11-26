package com.safralogic.backend.modules.ai.infrastructure.agent.tools.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Quantos alertas abertos a pessoa ainda não leu: o número do sino. */
public record UnreadAlertsToolResult(@JsonProperty("naoLidos") long unread) {
}
