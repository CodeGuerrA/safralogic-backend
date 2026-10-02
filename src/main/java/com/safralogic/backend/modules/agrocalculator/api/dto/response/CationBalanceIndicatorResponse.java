package com.safralogic.backend.modules.agrocalculator.api.dto.response;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonFormat;

import com.safralogic.backend.modules.agrocalculator.domain.model.CationBalanceIndicator;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Valor e interpretação vêm nulos quando o divisor é zero; o motivo diz por
 * quê. A faixa adequada acompanha sempre, para o agrônomo conferir a leitura.
 */
@Schema(description = "Indicador do balanço de cátions com a faixa adequada usada na interpretação")
public record CationBalanceIndicatorResponse(
        @Schema(description = "Valor arredondado a uma casa; nulo quando o divisor é zero", example = "4.0") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal value,
        @Schema(description = "Posição em relação à faixa adequada", example = "ADEQUATE") String interpretation,
        @Schema(description = "Interpretação por extenso", example = "Dentro da faixa adequada") String interpretationDescription,
        @Schema(description = "Limite inferior da faixa adequada (inclusivo)", example = "2") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal adequateLowerBound,
        @Schema(description = "Limite superior da faixa adequada (inclusivo)", example = "10") @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal adequateUpperBound,
        @Schema(description = "Motivo quando a relação não pode ser calculada", example = "Potássio igual a zero na amostra: relação Ca/K indefinida.") String reason,
        @Schema(description = "Fonte da faixa adequada", example = "ANDA, Boletim Técnico 2 (2004), Tabela 5A") String reference) {

    public static CationBalanceIndicatorResponse from(CationBalanceIndicator indicator) {
        return new CationBalanceIndicatorResponse(
                indicator.value(),
                indicator.interpretation() == null ? null : indicator.interpretation().name(),
                indicator.interpretation() == null ? null : indicator.interpretation().getDescription(),
                indicator.adequateLowerBound(),
                indicator.adequateUpperBound(),
                indicator.reason(),
                indicator.reference());
    }
}
