package com.safralogic.backend.modules.user.api.dto.response;

import java.time.Instant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Resultado do pedido de limpeza remota")
public record RemoteWipeResponse(

        @Schema(description = "Instante gravado do pedido (UTC)") Instant requestedAt,

        @Schema(description = "O Keycloak confirmou o encerramento das sessões. Falso não abre brecha: o refresh antigo segue recusado.") boolean sessionsRevoked
) {
}
