package com.safralogic.backend.modules.cycle.api.dto.request;

import java.time.LocalDate;
import java.util.UUID;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Corpo opcional do início de safra; sem corpo a safra começa hoje, como sempre")
public record CreateCycleRequest(

        @Schema(description = "Identificador de envio gerado pelo app (UUID). Reenviar o mesmo valor devolve a safra já criada. Vale por usuário.")
        UUID clientRequestId,

        @Schema(description = "Dia em que a safra foi iniciada no campo (yyyy-MM-dd). Mais de 24 h no futuro é recusado (422).", example = "2026-11-03")
        LocalDate startedOn
) {}
