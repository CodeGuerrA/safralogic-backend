package com.safralogic.backend.modules.zarc.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = """
        Perfil ZARC do talhão: manejo, nível de manejo e grupo de solo. O PUT substitui o perfil inteiro: quem salva só \
        o manejo deve mandar também o soilCode atual, senão o solo salvo é apagado.""")
public record ZarcProfileRequest(
        @Schema(description = "SEQUEIRO ou IRRIGADO", example = "SEQUEIRO") String management,
        @Schema(description = "Nível de manejo NM1 a NM4 (1 a 4); nulo deixa a janela assumir o menor que a tábua tem",
                example = "2", nullable = true) Integer managementLevel,
        @Schema(description = "Cod_Solo do grupo de solo escolhido pelo técnico (1 a 3 por argila, 11 a 16 para AD1 a AD6); "
                + "nulo tira o solo salvo", example = "12", nullable = true) Integer soilCode) {
}
