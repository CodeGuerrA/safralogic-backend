package com.safralogic.backend.modules.soilanalysis.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** Liga (ou desliga, com fieldId nulo) uma amostra do laudo ao talhão dela (EXT-09). */
public record SoilSampleLinkRequest(
        @Schema(description = "Talhão da amostra, da mesma fazenda do laudo; nulo desliga", example = "2") Long fieldId,
        @Schema(description = "Início da camada, em cm, quando o laudo não informa", example = "0") Integer depthFromCm,
        @Schema(description = "Fim da camada, em cm, quando o laudo não informa", example = "20") Integer depthToCm) {
}
