package com.safralogic.backend.modules.operation.api.dto.request;

import java.math.BigDecimal;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Corpo da correção do custo. {@code cost} nulo (ou campo ausente) deixa a operação sem custo; a correção troca o
 * valor, nunca o mantém, ao contrário do PUT da edição.
 */
@Schema(description = "Novo custo da operação")
public record UpdateOperationCostRequest(

        @ValidCost @Schema(description = "Custo total em R$, 0 ou mais, até 10 dígitos inteiros e 2 casas. null deixa a operação sem custo.", example = "1533.95", nullable = true, type = "number", minimum = "0") BigDecimal cost) {
}
