package com.safralogic.backend.modules.cycle.api.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Preço esperado da saca, para o ponto de equilíbrio antes da colheita")
public record ExpectedPriceRequest(

        @Positive(message = "O preço esperado da saca deve ser maior que zero.")
        @Digits(integer = 8, fraction = 2, message = "O preço esperado da saca deve ter até 8 dígitos inteiros e 2 casas decimais (centavos).")
        @Schema(description = "Preço esperado da saca em R$; nulo apaga o preço informado antes", example = "120.00",
                nullable = true)
        BigDecimal expectedSalePricePerBag) {
}
