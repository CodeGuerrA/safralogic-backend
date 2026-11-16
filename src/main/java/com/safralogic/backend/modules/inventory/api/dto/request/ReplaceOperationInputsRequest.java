package com.safralogic.backend.modules.inventory.api.dto.request;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** A lista inteira de insumos da operação: o que não vier é tirado. Lista vazia limpa os insumos. */
public record ReplaceOperationInputsRequest(
        @NotNull(message = "A lista de insumos é obrigatória") @Size(max = 30, message = "Uma operação aceita até 30 insumos.") @Valid List<Line> inputs) {

    public record Line(
            @NotNull(message = "O insumo é obrigatório") Long itemId,

            @NotNull(message = "A quantidade é obrigatória") @Positive(message = "A quantidade deve ser maior que zero.") @Digits(integer = 11, fraction = 3, message = "A quantidade aceita até 3 casas decimais.") BigDecimal quantity) {
    }
}
