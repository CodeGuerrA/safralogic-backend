package com.safralogic.backend.modules.zarc.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Perfil ZARC do talhão: manejo e nível de manejo")
public record ZarcProfileRequest(
        @Schema(description = "SEQUEIRO ou IRRIGADO", example = "SEQUEIRO") String management,
        @Schema(description = "Nível de manejo NM1 a NM4 (1 a 4); nulo deixa a janela assumir o menor que a tábua tem",
                example = "2", nullable = true) Integer managementLevel) {
}
