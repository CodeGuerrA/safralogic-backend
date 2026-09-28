package com.safralogic.backend.modules.soilanalysis.api.dto.request;

import java.math.BigDecimal;
import java.util.Map;

import com.safralogic.backend.modules.soilanalysis.domain.enums.EditableLayerField;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Correções da revisão humana de uma camada do laudo")
public record SoilAnalysisLayerReviewRequest(
        @Schema(description = "Campo → novo valor, nas unidades canônicas (cátions e H+Al em cmolc/dm³, "
                + "argila em %). Só os campos enviados mudam; null apaga (o laudo não traz o teor). "
                + "Vazio confirma a leitura como está.", example = "{\"ALUMINUM\": 1.5}")
        @NotNull(message = "Informe os valores revisados (vazio confirma a leitura)")
        Map<EditableLayerField, BigDecimal> values) {
}
