package com.safralogic.backend.modules.user.api.dto.response;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Estado do pedido de limpeza remota do aparelho")
public record WipeStatusResponse(

        @Schema(description = "Há pedido de limpeza mais novo que o instante informado") boolean wipeRequested,

        @Schema(description = "Instante do último pedido do usuário; nulo se nunca pediu", nullable = true) Instant requestedAt
) {
}
