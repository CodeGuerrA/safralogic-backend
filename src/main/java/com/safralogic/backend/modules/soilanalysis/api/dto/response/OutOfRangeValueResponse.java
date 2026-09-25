package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import java.math.BigDecimal;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Valor lido do laudo fora da faixa plausível do atributo")
public record OutOfRangeValueResponse(
        @Schema(description = "Atributo conferido", example = "POTASSIUM") String attribute,
        @Schema(description = "Valor gravado, na unidade canônica (cmolc/dm³, %, g/dm³)", example = "117") BigDecimal value,
        @Schema(description = "Menor valor plausível", example = "0") BigDecimal minimum,
        @Schema(description = "Maior valor plausível", example = "3") BigDecimal maximum,
        @Schema(description = "Unidades em que o número impresso ficaria dentro da faixa; vazia quando nenhuma explica o valor", example = "[\"MG_DM3\"]") List<String> suspectedUnits) {
}
