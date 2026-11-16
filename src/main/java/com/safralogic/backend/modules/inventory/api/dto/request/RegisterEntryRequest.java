package com.safralogic.backend.modules.inventory.api.dto.request;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RegisterEntryRequest(
        @NotNull(message = "A quantidade é obrigatória") @Positive(message = "A quantidade deve ser maior que zero.") @Digits(integer = 11, fraction = 3, message = "A quantidade aceita até 3 casas decimais.") BigDecimal quantity,

        @NotNull(message = "O preço unitário é obrigatório") @DecimalMin(value = "0.00", message = "O preço unitário não pode ser negativo.") @Digits(integer = 10, fraction = 4, message = "O preço aceita até 4 casas decimais.") BigDecimal unitCost,

        @NotNull(message = "A data da compra é obrigatória") @PastOrPresent(message = "A data da compra não pode ser futura.") LocalDate date,

        @Size(max = 255, message = "A observação deve ter no máximo 255 caracteres") String note) {
}
