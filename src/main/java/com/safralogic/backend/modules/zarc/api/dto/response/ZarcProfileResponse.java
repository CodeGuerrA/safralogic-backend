package com.safralogic.backend.modules.zarc.api.dto.response;

import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Perfil ZARC aplicado ao talhão")
public record ZarcProfileResponse(
        @Schema(description = "SEQUEIRO ou IRRIGADO") String management,
        @Schema(description = "NM 1 a 4; nulo quando não escolhido", nullable = true) Integer managementLevel,
        @Schema(description = "Cod_Solo do grupo de solo salvo no talhão; nulo sem solo salvo", nullable = true)
        Integer soilCode,
        @Schema(description = "Verdadeiro quando o técnico salvou o perfil; falso quando valem os padrões") boolean saved) {

    public static ZarcProfileResponse saved(ZarcFieldProfile profile) {
        return new ZarcProfileResponse(profile.management().name(), profile.managementLevel(),
                profile.soilGroup() == null ? null : profile.soilGroup().code(), true);
    }
}
