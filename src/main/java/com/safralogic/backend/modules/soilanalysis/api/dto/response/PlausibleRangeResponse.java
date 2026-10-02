package com.safralogic.backend.modules.soilanalysis.api.dto.response;

import com.safralogic.backend.modules.soilanalysis.domain.model.ReportedRange;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Faixa plausível de um atributo do laudo, na unidade pedida")
public record PlausibleRangeResponse(
        @Schema(description = "Atributo (PlausibleRange)", example = "CALCIUM") String attribute,
        @Schema(description = "Limite inferior plausível (inclusivo)", example = "0") String minimum,
        @Schema(description = "Limite superior plausível (inclusivo)", example = "40") String maximum) {

    /** Texto simples: "400", nunca "4.0E+2". */
    public static PlausibleRangeResponse from(ReportedRange range) {
        return new PlausibleRangeResponse(
                range.attribute().name(),
                range.minimum().toPlainString(),
                range.maximum().toPlainString());
    }
}
