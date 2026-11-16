package com.safralogic.backend.modules.cycle.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Colheita da safra, para o resultado: custo por saca, receita e lucro")
public record RecordHarvestRequest(

        @NotNull(message = "Informe as sacas colhidas (60 kg, do romaneio).")
        @DecimalMin(value = "0.00", message = "As sacas colhidas não podem ser negativas.")
        @Digits(integer = 10, fraction = 2, message = "As sacas devem ter até 10 dígitos inteiros e 2 casas decimais.")
        @Schema(description = "Sacas de 60 kg do romaneio, já com o desconto de umidade do comprador", example = "500")
        BigDecimal harvestedBags,

        @Positive(message = "A área colhida deve ser maior que zero.")
        @Digits(integer = 8, fraction = 4, message = "A área colhida deve ter até 8 dígitos inteiros e 4 casas decimais.")
        @Schema(description = "Área colhida em ha; sem ela, vale a área do talhão. Não pode passar da área do talhão.",
                example = "10", nullable = true)
        BigDecimal harvestedAreaHectares,

        @Positive(message = "O preço da saca deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "O preço da saca deve ter até 8 dígitos inteiros e 2 casas decimais (centavos).")
        @Schema(description = "Preço da saca em R$; sem ele, a safra mostra custo e produtividade, sem receita",
                example = "70.00", nullable = true)
        BigDecimal salePricePerBag) {
}
